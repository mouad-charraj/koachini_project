#!/usr/bin/env bash
# Build (or reuse), check, scan and publish one container image.
#   ci/image.sh <image-repo> <expected-uid> [extra docker build args...]
#   e.g. ci/image.sh ghcr.io/me/kochini-identity-service 10001 --build-arg SERVICE=identity-service
# Environment:
#   MODE    check   = build + scan only (pull requests, manual runs)
#           publish = also push to the registry (push on dev / test / main)
#   BRANCH  dev | test | main
#
# "Build once, promote the same image":
#   every image is tagged with the commit (<sha>) AND the source tree (tree-<hash>).
#   Merging dev -> test -> main keeps the same source tree, so on test/main the image built on dev
#   is found by its tree tag, scanned again (new CVEs appear every day) and deployed with its
#   ORIGINAL tag. Nothing is rebuilt between environments: prod runs the bytes that were tested.
# Writes $REPORTS_DIR/<image-name>.version with the tag to deploy.
source "$(dirname "$0")/lib.sh"

IMAGE=${1:?image repository}
EXPECTED_UID=${2:?expected uid}
shift 2
MODE=${MODE:-check}
BRANCH=${BRANCH:-$(git rev-parse --abbrev-ref HEAD)}
NAME=$(basename "$IMAGE")
SHA=$(git rev-parse --short=12 HEAD)
TREE="tree-$(git rev-parse --short=12 'HEAD^{tree}')"
VERSION=$SHA
REUSED=false

log "Lint Dockerfile (hadolint)"
docker run --rm -i "$HADOLINT_IMAGE" hadolint --failure-threshold warning - < Dockerfile

if [ "$MODE" = publish ] && [ "$BRANCH" != dev ] && docker pull -q "$IMAGE:$TREE" >/dev/null 2>&1; then
  VERSION=$(docker inspect -f '{{ index .Config.Labels "org.opencontainers.image.version" }}' "$IMAGE:$TREE")
  [ -n "$VERSION" ] || fail "$IMAGE:$TREE has no org.opencontainers.image.version label"
  docker tag "$IMAGE:$TREE" "$IMAGE:$VERSION"
  REUSED=true
  log "Promoting the image built on dev: $IMAGE:$VERSION (same source tree $TREE)"
else
  if [ "$MODE" = publish ] && [ "$BRANCH" != dev ]; then
    warn "No image for source tree $TREE: building it on $BRANCH. Changes should reach $BRANCH through dev."
  fi
  log "Build $IMAGE:$VERSION"
  docker build --pull \
    --build-arg APP_VERSION="$VERSION" \
    --build-arg VCS_REF="$(git rev-parse HEAD)" \
    --label org.opencontainers.image.version="$VERSION" \
    "$@" -t "$IMAGE:$VERSION" -t "$IMAGE:$TREE" .
fi

log "Image runs as non-root (uid $EXPECTED_UID)"
actual=$(docker run --rm --entrypoint id "$IMAGE:$VERSION" -u)
[ "$actual" = "$EXPECTED_UID" ] || fail "image runs as uid $actual, expected $EXPECTED_UID"

log "Image scan (Trivy): report HIGH+CRITICAL"
trivy image --scanners vuln --severity HIGH,CRITICAL --ignore-unfixed \
  --format sarif --output "$REPORTS_DIR/trivy-$NAME.sarif" "$IMAGE:$VERSION"

log "Gate: fixable CRITICAL vulnerabilities"
trivy image --scanners vuln --severity CRITICAL --ignore-unfixed --exit-code 1 --format table "$IMAGE:$VERSION" \
  || fail "$IMAGE:$VERSION has a CRITICAL vulnerability with a fix available: update the base image or the dependency."

log "SBOM (SPDX)"
trivy image --format spdx-json --output "$REPORTS_DIR/sbom-$NAME.spdx.json" "$IMAGE:$VERSION"

if [ "$MODE" = publish ]; then
  if $REUSED; then
    log "Already in the registry: nothing to push"
  else
    log "Push $IMAGE:$VERSION and $IMAGE:$TREE"
    docker push -q "$IMAGE:$VERSION"
    docker push -q "$IMAGE:$TREE"
  fi
fi

echo "$VERSION" > "$REPORTS_DIR/$NAME.version"
log "Version to deploy: $IMAGE:$VERSION"

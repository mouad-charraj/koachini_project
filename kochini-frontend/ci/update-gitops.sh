#!/usr/bin/env bash
# CD step: write the new image into the GitOps repository. Argo CD does the actual deployment.
#   ci/update-gitops.sh <env> <folder>=<image>:<tag> [<folder>=<image>:<tag>...]
#   e.g. ci/update-gitops.sh dev identity-service=ghcr.io/me/kochini-identity-service:3f2a9c1b7d4e
# Changes envs/<env>/<folder>/values.yaml (image.repository + image.tag) and pushes one commit.
# Environment:
#   GITOPS_REPO    https URL of the GitOps repo (https://github.com/<owner>/fitapp-gitops.git)
#   GITOPS_TOKEN   token allowed to push to it (GitHub fine-grained PAT / Azure DevOps PAT)
#   GITOPS_BRANCH  default main
#   SOURCE_REPO, SOURCE_SHA   written in the commit message (traceability: which commit is deployed)
source "$(dirname "$0")/lib.sh"

ENV=${1:?environment (dev|test|prod)}
shift
[ $# -gt 0 ] || fail "nothing to deploy"
: "${GITOPS_REPO:?set GITOPS_REPO}"
: "${GITOPS_TOKEN:?set GITOPS_TOKEN (secret)}"
GITOPS_BRANCH=${GITOPS_BRANCH:-main}

WORK=$(mktemp -d)
trap 'rm -rf "$WORK"' EXIT
# Token sent as an HTTP header, never written in a URL or in the logs.
BASIC=$(printf 'x-access-token:%s' "$GITOPS_TOKEN" | base64 | tr -d '\n')
if [ -n "${GITHUB_ACTIONS:-}" ]; then echo "::add-mask::$BASIC"; fi
if [ -n "${TF_BUILD:-}" ]; then echo "##vso[task.setsecret]$BASIC"; fi
AUTH="Authorization: Basic $BASIC"

log "Clone $GITOPS_REPO ($GITOPS_BRANCH)"
git -c http.extraHeader="$AUTH" clone -q --depth 20 --branch "$GITOPS_BRANCH" "$GITOPS_REPO" "$WORK"
cd "$WORK"
git config http.extraHeader "$AUTH"
git config user.name "fitapp-ci"
git config user.email "ci@fitapp.invalid"

deployed=()
for pair in "$@"; do
  folder=${pair%%=*}; ref=${pair#*=}
  repo=${ref%:*}; tag=${ref##*:}
  file="envs/$ENV/$folder/values.yaml"
  if [ ! -f "$file" ]; then
    warn "$file does not exist in the GitOps repo: $folder is not deployed to $ENV yet (create the folder to enable it)"
    continue
  fi
  REPO="$repo" TAG="$tag" yq -i '.image.repository = strenv(REPO) | .image.tag = strenv(TAG)' "$file"
  deployed+=("$folder:$tag")
done

if git diff --quiet; then
  log "GitOps repo already up to date for $ENV: nothing to commit"
  exit 0
fi

git commit -q -am "deploy($ENV): ${deployed[*]}" \
  -m "source: ${SOURCE_REPO:-unknown}@${SOURCE_SHA:-unknown}"

# Backend and frontend pipelines can push at the same time: rebase and retry.
for attempt in 1 2 3 4 5; do
  if git push -q origin "HEAD:$GITOPS_BRANCH"; then
    log "Pushed: ${deployed[*]} -> $ENV. Argo CD will sync it (about 3 minutes, or click Refresh)."
    exit 0
  fi
  warn "push rejected (attempt $attempt), rebasing on the latest $GITOPS_BRANCH"
  sleep $((attempt * 3))
  git pull -q --rebase origin "$GITOPS_BRANCH"
done
fail "could not push to $GITOPS_REPO after 5 attempts"

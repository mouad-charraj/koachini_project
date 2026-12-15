#!/usr/bin/env bash
# Shared helpers for the ci/*.sh scripts.
# The pipelines (GitHub Actions AND Azure DevOps) only orchestrate: all the logic lives in ci/*.sh,
# so both platforms run exactly the same checks, and every script also runs on a laptop with Docker.
set -euo pipefail

# Pinned tool images: one place to upgrade them.
GITLEAKS_IMAGE="zricethezav/gitleaks:v8.21.2"
SEMGREP_IMAGE="semgrep/semgrep:1.99.0"
TRIVY_IMAGE="aquasec/trivy:0.58.1"
HADOLINT_IMAGE="hadolint/hadolint:v2.12.0"

REPORTS_DIR="${REPORTS_DIR:-reports}"
TRIVY_CACHE="${TRIVY_CACHE:-$HOME/.cache/trivy}"
mkdir -p "$REPORTS_DIR" "$TRIVY_CACHE"

log() { echo "==> $*"; }

# Annotations that show up in the run summary of both platforms.
warn() {
  if [ -n "${GITHUB_ACTIONS:-}" ]; then echo "::warning::$*"
  elif [ -n "${TF_BUILD:-}" ]; then echo "##vso[task.logissue type=warning]$*"
  else echo "WARNING: $*" >&2; fi
}
fail() {
  if [ -n "${GITHUB_ACTIONS:-}" ]; then echo "::error::$*"
  elif [ -n "${TF_BUILD:-}" ]; then echo "##vso[task.logissue type=error]$*"
  else echo "ERROR: $*" >&2; fi
  exit 1
}

# Run a tool container as the current user, with the repository mounted at /src.
tool() {
  local image=$1; shift
  docker run --rm --user "$(id -u):$(id -g)" -e HOME=/tmp \
    -e GIT_CONFIG_COUNT=1 -e GIT_CONFIG_KEY_0=safe.directory -e GIT_CONFIG_VALUE_0='*' \
    -v "$PWD:/src" -w /src "$image" "$@"
}

# Trivy needs the Docker socket to scan local images, and a cache for its vulnerability database.
trivy() {
  docker run --rm -v /var/run/docker.sock:/var/run/docker.sock -v "$TRIVY_CACHE:/root/.cache/trivy" \
    -v "$PWD:/src" -w /src "$TRIVY_IMAGE" "$@"
}

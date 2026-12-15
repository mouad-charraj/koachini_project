#!/usr/bin/env bash
# Secret scan of the whole git history (needs a full clone: fetch-depth 0).
# Fails if a password, key or token was ever committed. Findings are redacted in the logs.
# False positive (e.g. a test key)? Add it to .gitleaksignore (fingerprint from the report).
source "$(dirname "$0")/lib.sh"

log "Secret scan (gitleaks)"
tool "$GITLEAKS_IMAGE" detect --source /src --redact --no-banner \
  --report-format sarif --report-path "/src/$REPORTS_DIR/gitleaks.sarif" \
  || fail "gitleaks found secrets in the git history (see $REPORTS_DIR/gitleaks.sarif). Rotate them, then rewrite the history."
log "No secret found"

#!/usr/bin/env bash
# SAST with Semgrep. Usage: ci/sast.sh <ruleset> [<ruleset>...]   e.g. ci/sast.sh p/default p/java
# Every finding goes to the SARIF report; only ERROR-level findings fail the build.
source "$(dirname "$0")/lib.sh"
[ $# -gt 0 ] || set -- p/default

configs=()
for c in "$@"; do configs+=(--config "$c"); done

log "SAST (Semgrep: $*)"
tool "$SEMGREP_IMAGE" semgrep scan --metrics=off "${configs[@]}" \
  --exclude "$REPORTS_DIR" --sarif --output "$REPORTS_DIR/semgrep.sarif"

errors=$(jq '[.runs[].results[] | select(.level == "error")] | length' "$REPORTS_DIR/semgrep.sarif")
total=$(jq '[.runs[].results[]] | length' "$REPORTS_DIR/semgrep.sarif")
log "Semgrep: $total finding(s), $errors blocking (ERROR)"
[ "$errors" -eq 0 ] || fail "Semgrep found $errors ERROR-level issue(s). Fix them or justify with '// nosemgrep: <rule-id>'."

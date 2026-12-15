#!/usr/bin/env bash
# SCA: known vulnerabilities in third-party dependencies (pom.xml / package-lock.json), with Trivy.
# HIGH and CRITICAL go to the SARIF report; a CRITICAL that already has a fix fails the build.
source "$(dirname "$0")/lib.sh"

log "Dependency scan (Trivy fs)"
trivy fs --scanners vuln --skip-dirs node_modules --skip-dirs "$REPORTS_DIR" \
  --severity HIGH,CRITICAL --format sarif --output "$REPORTS_DIR/trivy-deps.sarif" .

log "Gate: fixable CRITICAL vulnerabilities"
trivy fs --scanners vuln --skip-dirs node_modules --skip-dirs "$REPORTS_DIR" \
  --severity CRITICAL --ignore-unfixed --exit-code 1 --format table . \
  || fail "A dependency has a CRITICAL vulnerability with a fix available: upgrade it."

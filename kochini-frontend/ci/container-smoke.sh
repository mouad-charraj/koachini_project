#!/usr/bin/env bash
# Run the image the way Kubernetes will (read-only root filesystem, no capabilities, no privilege
# escalation) and check that it serves the app, the runtime config and the security headers.
#   ci/container-smoke.sh <image:tag>
source "$(dirname "$0")/lib.sh"
IMAGE=${1:?image:tag}

cleanup() { docker logs fe-smoke > "$REPORTS_DIR/container.log" 2>&1 || true; docker rm -f fe-smoke >/dev/null 2>&1 || true; }
trap cleanup EXIT

docker run -d --name fe-smoke --read-only --tmpfs /tmp --cap-drop ALL --security-opt no-new-privileges \
  -e API_URL=https://api.example.test/api -p 8080:8080 "$IMAGE" >/dev/null

for _ in $(seq 1 30); do curl -fsS http://localhost:8080/healthz >/dev/null 2>&1 && break; sleep 1; done
curl -fsS http://localhost:8080/healthz >/dev/null                                || fail "/healthz does not answer"
curl -fsS http://localhost:8080/app/workouts | grep -q '<div id="root">'          || fail "SPA route not served"
curl -fsS http://localhost:8080/env-config.js | grep -q 'api.example.test'        || fail "runtime config not injected"
curl -fsSI http://localhost:8080/ | grep -qi 'content-security-policy'           || fail "CSP header missing"
log "Container smoke test passed"

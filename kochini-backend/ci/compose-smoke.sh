#!/usr/bin/env bash
# Integration check before any image is published: start the backend stack with Docker Compose
# (throw-away CI passwords, demo profile, no Open Food Facts calls) and run scripts/smoke-test.sh
# through the gateway. Always stops the stack and keeps the logs in $REPORTS_DIR/compose.log.
source "$(dirname "$0")/lib.sh"

export POSTGRES_PASSWORD=ci-postgres IDENTITY_DB_PASSWORD=ci-identity TRAINING_DB_PASSWORD=ci-training \
       NUTRITION_DB_PASSWORD=ci-nutrition COACHING_DB_PASSWORD=ci-coaching \
       SPRING_PROFILES_ACTIVE=demo DEMO_PASSWORD=ci-demo-pass1 OFF_IMPORT_ON_STARTUP=false OFF_ENABLED=false

SERVICES=(postgres identity-service training-service nutrition-service coaching-service api-gateway)
cleanup() {
  docker compose logs --no-color > "$REPORTS_DIR/compose.log" 2>&1 || true
  docker compose down -v --remove-orphans >/dev/null 2>&1 || true
}
trap cleanup EXIT

log "Start backend stack (the web client is in its own repository, not started here)"
docker compose up -d --build --wait --wait-timeout 420 "${SERVICES[@]}"

log "Smoke test through the gateway"
bash scripts/smoke-test.sh http://localhost:8081

#!/usr/bin/env bash
# End-to-end check of a running stack through the gateway (used by CI and after `docker compose up`).
# Needs the "demo" profile (demo accounts) and curl + jq.
#   DEMO_PASSWORD=... ./scripts/smoke-test.sh [http://localhost:8081]
set -euo pipefail

BASE="${1:-http://localhost:8081}"
API="$BASE/api"
PASS="${DEMO_PASSWORD:?set DEMO_PASSWORD}"
TODAY=$(date +%F)
fail() { echo "FAIL: $*" >&2; exit 1; }
ok() { echo "ok   $*"; }

# call METHOD PATH [TOKEN] [JSON] -> prints body, stores status in $STATUS
call() {
  local method=$1 path=$2 token=${3:-} body=${4:-}
  local args=(-sS -o /tmp/smoke-body -w '%{http_code}' -X "$method" "$API$path" -H 'Content-Type: application/json')
  [ -n "$token" ] && args+=(-H "Authorization: Bearer $token")
  [ -n "$body" ] && args+=(--data "$body")
  STATUS=$(curl "${args[@]}")
  cat /tmp/smoke-body
}
expect() { [ "$STATUS" = "$1" ] || fail "$2: expected HTTP $1, got $STATUS: $(cat /tmp/smoke-body)"; ok "$2 ($STATUS)"; }

echo "Waiting for $BASE ..."
for i in $(seq 1 90); do
  if curl -fsS "$BASE/actuator/health" >/dev/null 2>&1 && \
     [ "$(curl -s -o /dev/null -w '%{http_code}' -X POST "$API/auth/login" -H 'Content-Type: application/json' -d '{}')" = "400" ]; then
    break
  fi
  [ "$i" = 90 ] && fail "stack did not come up"
  sleep 2
done

# --- security ---
call GET /foods?q=oats >/dev/null; expect 401 "no token is rejected by the gateway"
call GET /foods?q=oats "not.a.token" >/dev/null; expect 401 "forged token is rejected"

# --- identity ---
call POST /auth/login "" '{"email":"sara@kochini.app","password":"wrong-password1"}' >/dev/null; expect 401 "wrong password"
LOGIN=$(call POST /auth/login "" "{\"email\":\"Sara@Example.com\",\"password\":\"$PASS\"}"); expect 200 "athlete login"
SARA=$(jq -r .accessToken <<<"$LOGIN"); REFRESH=$(jq -r .refreshToken <<<"$LOGIN")
[ "$(jq -r .user.role <<<"$LOGIN")" = "user" ] || fail "role claim"
call GET /users/me "$SARA" | jq -e '.email == "sara@kochini.app"' >/dev/null; expect 200 "profile"
call GET /users "$SARA" >/dev/null; expect 403 "athlete cannot list users"

EMAIL="smoke-$(date +%s)-$RANDOM@example.com"
call POST /auth/register "" "{\"name\":\"Smoke\",\"email\":\"$EMAIL\",\"password\":\"short\"}" | jq -e '.errors.password' >/dev/null; expect 400 "weak password has a field error"
call POST /auth/register "" "{\"name\":\"Smoke\",\"email\":\"$EMAIL\",\"password\":\"smoke-test-123\"}" >/dev/null; expect 201 "register"
call POST /auth/register "" "{\"name\":\"Smoke\",\"email\":\"$EMAIL\",\"password\":\"smoke-test-123\"}" >/dev/null; expect 409 "duplicate email"

NEW=$(call POST /auth/refresh "" "{\"refreshToken\":\"$REFRESH\"}"); expect 200 "refresh"
call POST /auth/refresh "" "{\"refreshToken\":\"$REFRESH\"}" >/dev/null; expect 401 "rotated refresh token cannot be reused"
SARA=$(jq -r .accessToken <<<"$NEW")

# --- training ---
call GET "/exercises?muscle=Glutes" "$SARA" | jq -e 'map(.id) | index("hip-thrust") != null' >/dev/null; expect 200 "exercise catalogue"
W=$(call POST /workouts "$SARA" "{\"name\":\"Smoke A\",\"date\":\"$TODAY\",\"exercises\":[{\"exerciseId\":\"back-squat\",\"restSec\":120,\"sets\":[{\"reps\":5,\"weight\":60}]}]}"); expect 201 "plan workout"
WID=$(jq -r .id <<<"$W")
call POST "/workouts/$WID/complete" "$SARA" '{"durationMin":45,"exercises":[{"exerciseId":"back-squat","restSec":120,"sets":[{"reps":5,"weight":70,"done":true}]}]}' >/dev/null; expect 200 "log workout"
call GET /workouts/records "$SARA" | jq -e 'any(.exerciseId == "back-squat" and .weight >= 70)' >/dev/null; expect 200 "personal record"

# --- nutrition ---
FOODS=$(call GET "/foods?q=oats" "$SARA"); expect 200 "food search"
FID=$(jq -r 'map(select(.name | test("oats"; "i")))[0].id' <<<"$FOODS"); [ "$FID" != "null" ] || fail "seed food missing"
call POST /diary "$SARA" "{\"date\":\"$TODAY\",\"slot\":\"Breakfast\",\"foodId\":\"$FID\",\"qty\":60}" >/dev/null; expect 201 "log food"
call GET "/diary?date=$TODAY" "$SARA" | jq -e 'length >= 1 and .[0].food.kcal > 0' >/dev/null; expect 200 "diary day"
call GET /nutrition/goals "$SARA" | jq -e '.kcal > 0' >/dev/null; expect 200 "goals"

# --- coaching ---
COACH_ID=00000000-0000-4000-8000-000000000101
call GET /coaches "$SARA" | jq -e "any(.id == \"$COACH_ID\")" >/dev/null; expect 200 "coach list"
SMOKE=$(call POST /auth/login "" "{\"email\":\"$EMAIL\",\"password\":\"smoke-test-123\"}" | jq -r .accessToken)
REQ=$(call POST /coaching-requests "$SMOKE" "{\"coachId\":\"$COACH_ID\",\"message\":\"Smoke test\",\"shareData\":true}"); expect 201 "request a coach"
RID=$(jq -r .id <<<"$REQ")
call POST "/coaching-requests/$RID/accept" "$SMOKE" >/dev/null; expect 403 "athlete cannot accept"
COACH=$(call POST /auth/login "" "{\"email\":\"youssef@kochini.app\",\"password\":\"$PASS\"}" | jq -r .accessToken)
call GET /coaching-requests/incoming "$COACH" | jq -e "any(.id == \"$RID\")" >/dev/null; expect 200 "coach inbox"
call POST "/coaching-requests/$RID/accept" "$COACH" | jq -e '.status == "accepted"' >/dev/null; expect 200 "coach accepts"


# --- messaging (athlete <-> coach, only once coaching is accepted) ---
SMOKE_ID=$(call GET /users/me "$SMOKE" | jq -r .id)
call POST "/messages/$COACH_ID" "$SMOKE" '{"body":"Hello coach"}' >/dev/null; expect 201 "athlete writes to coach"
call GET /messages/conversations "$COACH" | jq -e "any(.partnerId == \"$SMOKE_ID\" and .unread >= 1)" >/dev/null; expect 200 "coach sees unread conversation"
call GET "/messages/$SMOKE_ID" "$COACH" | jq -e 'last.body == "Hello coach"' >/dev/null; expect 200 "coach reads thread"
call POST "/messages/$SMOKE_ID" "$SARA" '{"body":"not my coach"}' >/dev/null; expect 404 "no chat without coaching"

echo "Smoke test passed."

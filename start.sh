#!/usr/bin/env bash
# Start the whole KOCHINI stack (PostgreSQL, backend services, gateway, web client) with Docker Compose.
#   ./start.sh            build if needed, start in the background, wait until healthy
#   ./start.sh --rebuild  rebuild every image first (after code changes)
#   ./start.sh --logs     same as default, then follow the logs (Ctrl+C stops following, not the stack)
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
BACKEND="$ROOT/kochini-backend"
compose() { docker compose --project-directory "$BACKEND" -f "$BACKEND/docker-compose.yml" "$@"; }

REBUILD=false; LOGS=false
for arg in "$@"; do
  case "$arg" in
    --rebuild) REBUILD=true ;;
    --logs) LOGS=true ;;
    -h|--help) sed -n '2,5p' "$0"; exit 0 ;;
    *) echo "Unknown option: $arg (try --help)" >&2; exit 1 ;;
  esac
done

if ! docker info >/dev/null 2>&1; then
  echo "Docker is not reachable. Start it with: sudo systemctl start docker" >&2
  echo "(and make sure your user can use it, e.g. member of the 'docker' group)" >&2
  exit 1
fi
[ -d "$ROOT/kochini-frontend" ] || { echo "kochini-frontend not found next to kochini-backend" >&2; exit 1; }

# First run: create .env from the example with random database passwords.
if [ ! -f "$BACKEND/.env" ]; then
  echo "Creating kochini-backend/.env with random passwords..."
  cp "$BACKEND/.env.example" "$BACKEND/.env"
  for key in POSTGRES_PASSWORD IDENTITY_DB_PASSWORD TRAINING_DB_PASSWORD NUTRITION_DB_PASSWORD COACHING_DB_PASSWORD DEMO_PASSWORD; do
    value="$(openssl rand -hex 12)"
    [ "$key" = DEMO_PASSWORD ] && value="Demo-${value}1"
    sed -i "s|^$key=.*|$key=$value|" "$BACKEND/.env"
  done
  chmod 600 "$BACKEND/.env"
fi

if $REBUILD; then compose build --pull; fi
echo "Starting KOCHINI (first build can take several minutes)..."
compose up -d --build --wait --wait-timeout 600

DEMO_PASSWORD="$(grep -E '^DEMO_PASSWORD=' "$BACKEND/.env" | cut -d= -f2-)"
cat <<INFO

KOCHINI is running.
  Web client   http://localhost:8080
  API gateway  http://localhost:8081/api
  Demo logins  sara@kochini.app (athlete), youssef@kochini.app (coach), admin@kochini.app (admin)
  Password     ${DEMO_PASSWORD}   (DEMO_PASSWORD in kochini-backend/.env)

Status: docker compose --project-directory kochini-backend ps
Stop:   ./stop.sh
INFO

if $LOGS; then compose logs -f; fi

#!/usr/bin/env bash
# Stop or clean up the KOCHINI stack.
#   ./stop.sh                 stop the containers (keeps containers, images and data; ./start.sh resumes fast)
#   ./stop.sh --down          stop and remove the containers and networks (keeps images and data)
#   ./stop.sh --images        remove containers + the images (KOCHINI images and postgres); next start rebuilds
#   ./stop.sh --volumes       remove containers + the database volume: ALL DATA IS DELETED (accounts, diary, workouts)
#   ./stop.sh --all           --images and --volumes together, plus the Docker build cache
#   add -y to skip the confirmation for --volumes / --all
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
BACKEND="$ROOT/kochini-backend"
compose() { docker compose --project-directory "$BACKEND" -f "$BACKEND/docker-compose.yml" "$@"; }

MODE=stop; YES=false
for arg in "$@"; do
  case "$arg" in
    --down) MODE=down ;;
    --images) MODE=images ;;
    --volumes) MODE=volumes ;;
    --all) MODE=all ;;
    -y|--yes) YES=true ;;
    -h|--help) sed -n '2,8p' "$0"; exit 0 ;;
    *) echo "Unknown option: $arg (try --help)" >&2; exit 1 ;;
  esac
done

docker info >/dev/null 2>&1 || { echo "Docker is not reachable (sudo systemctl start docker)." >&2; exit 1; }
# compose needs the variables from .env even to stop; fall back to the example if .env is gone
[ -f "$BACKEND/.env" ] || export POSTGRES_PASSWORD=x IDENTITY_DB_PASSWORD=x TRAINING_DB_PASSWORD=x NUTRITION_DB_PASSWORD=x COACHING_DB_PASSWORD=x

confirm() {
  $YES && return 0
  read -r -p "$1 Type 'yes' to continue: " answer
  [ "$answer" = yes ] || { echo "Cancelled."; exit 1; }
}

case "$MODE" in
  stop)
    compose stop
    echo "Stopped. Data and images kept. Start again with ./start.sh" ;;
  down)
    compose down --remove-orphans
    echo "Containers and networks removed. Data and images kept." ;;
  images)
    compose down --remove-orphans --rmi all
    echo "Containers and images removed. Data kept. Next ./start.sh rebuilds the images." ;;
  volumes)
    confirm "This deletes the PostgreSQL volume: every account, diary entry and workout is lost."
    compose down --remove-orphans --volumes
    echo "Containers and database volume removed. Images kept." ;;
  all)
    confirm "This deletes the database volume (all data), the images and the build cache."
    compose down --remove-orphans --volumes --rmi all
    docker builder prune -f >/dev/null
    echo "Everything removed: containers, networks, images, database volume, build cache." ;;
esac

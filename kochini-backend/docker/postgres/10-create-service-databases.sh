#!/bin/sh
# Runs once, when the PostgreSQL volume is first created (docker-entrypoint-initdb.d).
# One database and one login role per service: a service can only read and change its own data.
# Passwords come from the environment (see .env.example); they are passed as psql variables, never pasted into SQL.
set -eu

for svc in identity training nutrition coaching; do
  var=$(echo "${svc}_DB_PASSWORD" | tr '[:lower:]' '[:upper:]')
  eval "pass=\${$var:-}"
  if [ -z "$pass" ]; then
    echo "postgres-init: $var is not set" >&2
    exit 1
  fi
  psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres -v svc="$svc" -v pass="$pass" <<'SQL'
CREATE ROLE :"svc" LOGIN PASSWORD :'pass';
CREATE DATABASE :"svc" OWNER :"svc";
REVOKE ALL ON DATABASE :"svc" FROM PUBLIC;
SQL
  echo "postgres-init: database '$svc' ready"
done

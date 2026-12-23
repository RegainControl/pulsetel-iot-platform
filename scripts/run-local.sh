#!/usr/bin/env bash
# Load local.env and start the Spring Boot backend with the 'local' profile.
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

if [ ! -f local.env ]; then
  echo "local.env not found. Run ./scripts/init.sh first." >&2
  exit 1
fi

# shellcheck disable=SC1091
set -a
. ./local.env
set +a

if [ -z "${DB_PASSWORD:-}" ]; then
  echo "ERROR: set DB_PASSWORD in local.env (your local MySQL root password)." >&2
  exit 1
fi

mvn spring-boot:run -Dspring-boot.run.profiles=local "$@"

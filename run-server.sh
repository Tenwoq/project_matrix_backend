#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")"

if [ -f ".env.local" ]; then
  set -a
  # shellcheck disable=SC1091
  source ".env.local"
  set +a
fi

if command -v /usr/libexec/java_home >/dev/null 2>&1; then
  export JAVA_HOME="$(/usr/libexec/java_home -v 21)"
  export PATH="$JAVA_HOME/bin:$PATH"
fi

required_vars=(
  MIN_DATABASE_URL
  MIN_JWT_SECRET
  MIN_MATRIX_SERVER_NAME
  MIN_FIREBASE_CREDENTIALS_PATH
)

for name in "${required_vars[@]}"; do
  if [ -z "${!name:-}" ]; then
    echo "Missing $name. Set it in .env.local or export it before running." >&2
    exit 1
  fi
done

./gradlew run

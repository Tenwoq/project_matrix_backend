#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")"

if [ -f ".env.local" ]; then
  set -a
  # shellcheck disable=SC1091
  source ".env.local"
  set +a
fi

java_home_path="${JAVA_HOME:-}"
java_path="$PATH"
java_tool_options="${JAVA_TOOL_OPTIONS:-}"
if command -v /usr/libexec/java_home >/dev/null 2>&1; then
  java_home_path="$(/usr/libexec/java_home -v 21)"
  java_path="$java_home_path/bin:$PATH"
fi
java_tool_options="$java_tool_options -Djava.net.preferIPv4Stack=true -Djava.net.preferIPv6Addresses=false"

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

env JAVA_HOME="$java_home_path" PATH="$java_path" JAVA_TOOL_OPTIONS="$java_tool_options" ./gradlew run

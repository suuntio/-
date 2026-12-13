#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
APP_HOME="$(cd -- "$SCRIPT_DIR/../.." && pwd)"
SERVER_JAR="$APP_HOME/build/libs/messenger-server-1.1.0-all.jar"
CONFIG="$APP_HOME/config/server.properties"
LOG_DIR="${XDG_STATE_HOME:-$HOME/.local/state}/tcp-lobby-messenger/logs"

JAVA_BIN="${JAVA_HOME:+$JAVA_HOME/bin/java}"
if [[ -z "$JAVA_BIN" || ! -x "$JAVA_BIN" ]]; then
  JAVA_BIN="$(command -v java || true)"
fi
if [[ -z "$JAVA_BIN" ]]; then
  echo "Java 17 or newer was not found. Install a 64-bit JDK and try again." >&2
  exit 1
fi
JAVA_MAJOR="$("$JAVA_BIN" -XshowSettings:properties -version 2>&1 | sed -n 's/^[[:space:]]*java.version = \([0-9][0-9]*\).*/\1/p' | head -n 1)"
if [[ -z "$JAVA_MAJOR" || "$JAVA_MAJOR" -lt 17 ]]; then
  echo "Java 17 or newer is required. Selected executable: $JAVA_BIN" >&2
  exit 1
fi

mkdir -p "$LOG_DIR"
run_server() {
  exec "$JAVA_BIN" \
    -Dfile.encoding=UTF-8 \
    -DlogFile="$LOG_DIR/server.log" \
    -jar "$SERVER_JAR" \
    --config "$CONFIG" "$@"
}
case $# in
  0) run_server ;;
  1) run_server --host "$1" ;;
  2) run_server --host "$1" --port "$2" ;;
  *) echo "Usage: $0 [host [port]]" >&2; exit 1 ;;
esac

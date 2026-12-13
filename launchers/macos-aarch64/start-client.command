#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "$0")" && pwd)"
APP_HOME="$(cd -- "$SCRIPT_DIR/../.." && pwd)"
CLIENT_JAR="$APP_HOME/build/libs/messenger-client-1.1.0-macos-aarch64.jar"
CONFIG="$APP_HOME/config/server.properties"
LOG_DIR="$HOME/Library/Logs/TcpLobbyMessenger"
FX_CACHE="$HOME/Library/Caches/TcpLobbyMessenger/javafx"

if [[ "$(uname -m)" != "arm64" ]]; then
  echo "This launcher is for Apple Silicon. Use launchers/macos-x64 on Intel Mac." >&2
  exit 1
fi
JAVA_BIN="${JAVA_HOME:+$JAVA_HOME/bin/java}"
if [[ -z "$JAVA_BIN" || ! -x "$JAVA_BIN" ]]; then
  JAVA_BIN="$(command -v java || true)"
fi
if [[ -z "$JAVA_BIN" ]]; then
  echo "Java 17 or newer was not found. Install an ARM64 JDK and try again." >&2
  exit 1
fi
JAVA_MAJOR="$("$JAVA_BIN" -XshowSettings:properties -version 2>&1 | sed -n 's/^[[:space:]]*java.version = \([0-9][0-9]*\).*/\1/p' | head -n 1)"
JAVA_ARCH="$("$JAVA_BIN" -XshowSettings:properties -version 2>&1 | sed -n 's/^[[:space:]]*os.arch = \(.*\)/\1/p' | head -n 1)"
if [[ -z "$JAVA_MAJOR" || "$JAVA_MAJOR" -lt 17 ]]; then
  echo "Java 17 or newer is required. Selected executable: $JAVA_BIN" >&2
  exit 1
fi
if [[ "$JAVA_ARCH" != "aarch64" && "$JAVA_ARCH" != "arm64" ]]; then
  echo "An ARM64 JDK is required on Apple Silicon. Detected architecture: $JAVA_ARCH" >&2
  exit 1
fi

mkdir -p "$LOG_DIR" "$FX_CACHE"
exec "$JAVA_BIN" -Dfile.encoding=UTF-8 -Djavafx.cachedir="$FX_CACHE" \
  -Dmessenger.config="$CONFIG" -DlogFile="$LOG_DIR/client.log" -jar "$CLIENT_JAR"

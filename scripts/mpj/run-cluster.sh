#!/usr/bin/env bash
# --- Two-node LXC Proxmox MPJ Express niodev launcher ------------------------
# Runs Rank 0 on CT 120 (192.168.20.120) and Rank 1 on CT 121 (192.168.20.121)
# over TCP/NIO (no Docker). Requires passwordless SSH and mpjboot on both nodes.

set -euo pipefail
cd "$(dirname "$0")/../.."

MPJ_HOME="${MPJ_HOME:-$HOME/mpj-v0_44}"
export MPJ_HOME
MPJ_JAR="${MPJ_HOME}/lib/mpj.jar"
MACHINES_FILE="scripts/mpj/machines"
OUT_DIR="target/classes"
SOURCES_LIST="target/sources.txt"

if [[ ! -f "$MPJ_JAR" ]]; then
    echo "[ERROR] mpj.jar not found at ${MPJ_JAR}. Run scripts/mpj/setup-mpj.sh first." >&2
    exit 1
fi

mkdir -p "$OUT_DIR"
find src/main/java -name "*.java" | sort > "$SOURCES_LIST"
javac --release 21 -encoding UTF-8 -cp "$MPJ_JAR" -d "$OUT_DIR" @"$SOURCES_LIST"

exec "${MPJ_HOME}/bin/mpjrun.sh" \
    -np 2 \
    -dev niodev \
    -machinesfile "$MACHINES_FILE" \
    -cp "$OUT_DIR" \
    --add-opens java.base/java.lang=ALL-UNNAMED \
    --add-opens java.base/sun.nio.ch=ALL-UNNAMED \
    --add-opens java.base/java.net=ALL-UNNAMED \
    -Dstdout.encoding=UTF-8 \
    ru.ulstu.sspr.main.Application "$@"

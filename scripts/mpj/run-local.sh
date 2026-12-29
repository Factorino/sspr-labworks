#!/usr/bin/env bash
# --- Local 2-process MPJ Express multicore launcher --------------------------
# Compiles Lab 2.4 against $MPJ_HOME/lib/mpj.jar and runs 2 MPI ranks locally.

set -euo pipefail
cd "$(dirname "$0")/../.."

MPJ_HOME="${MPJ_HOME:-$HOME/mpj-v0_44}"
export MPJ_HOME
MPJ_JAR="${MPJ_HOME}/lib/mpj.jar"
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
    -dev multicore \
    -cp "$OUT_DIR" \
    -Dstdout.encoding=UTF-8 \
    ru.ulstu.sspr.main.Application "$@"

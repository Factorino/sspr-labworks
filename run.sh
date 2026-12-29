#!/usr/bin/env bash
# --- Lab 2.3 Java Concurrency CLI launcher (Linux / LXC Proxmox) -------------
# Compiles main sources with JDK 21 and runs the console benchmark.
# Usage: ./run.sh [--size 2000 | --rows 50000 --cols 1001] [--threads 2]

set -euo pipefail
cd "$(dirname "$0")"

# --- Configuration -----------------------------------------------------------

SRC_DIR="src/main/java"
OUT_DIR="target/classes"
SOURCES_LIST="target/sources.txt"
MAIN_CLASS="ru.ulstu.sspr.main.Application"

# --- Compile -----------------------------------------------------------------

mkdir -p "$OUT_DIR"
find "$SRC_DIR" -name "*.java" | sort > "$SOURCES_LIST"
javac --release 21 -encoding UTF-8 -d "$OUT_DIR" @"$SOURCES_LIST"

# --- Launch ------------------------------------------------------------------

if [[ "${1:-}" == "--compile-only" ]]; then
    exit 0
fi

exec java -Dfile.encoding=UTF-8 -cp "$OUT_DIR" "$MAIN_CLASS" "$@"

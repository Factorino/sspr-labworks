#!/usr/bin/env bash
# --- Spring Boot Coordinator launcher for LXC Proxmox (CT 120) ---------------
# Usage: ./scripts/spring/run-coordinator.sh [port] [comma-separated worker URLs]

set -euo pipefail
cd "$(dirname "$0")/../.."

PORT="${1:-8080}"
WORKERS="${2:-http://192.168.20.120:8081,http://192.168.20.121:8081}"
JAR_PATH="target/sspr-2.0.0.jar"

if [[ ! -f "$JAR_PATH" ]]; then
    mvn -B -DskipTests package
fi

exec java -jar "$JAR_PATH" \
    --spring.profiles.active=coordinator \
    --server.port="$PORT" \
    --sspr.node-id=ct120-coordinator \
    --sspr.workers="$WORKERS"

#!/usr/bin/env bash
# --- Spring Boot Worker launcher for LXC Proxmox (CT 120 / CT 121) -----------
# Usage: ./scripts/spring/run-worker.sh <node-id> [port]
# Example (CT 120): ./scripts/spring/run-worker.sh ct120-worker 8081
# Example (CT 121): ./scripts/spring/run-worker.sh ct121-worker 8081

set -euo pipefail
cd "$(dirname "$0")/../.."

NODE_ID="${1:-worker-node}"
PORT="${2:-8081}"
JAR_PATH="target/sspr-2.0.0.jar"

if [[ ! -f "$JAR_PATH" ]]; then
    mvn -B -DskipTests package
fi

exec java -jar "$JAR_PATH" \
    --spring.profiles.active=worker \
    --server.port="$PORT" \
    --sspr.node-id="$NODE_ID"

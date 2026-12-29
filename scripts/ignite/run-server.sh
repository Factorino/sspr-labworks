#!/usr/bin/env bash
# --- Apache Ignite Server Node launcher for LXC Proxmox (CT 120 / CT 121) ----
# Usage: ./scripts/ignite/run-server.sh <node-name> [addresses]
# Example (CT 120): ./scripts/ignite/run-server.sh ct120-ignite
# Example (CT 121): ./scripts/ignite/run-server.sh ct121-ignite

set -euo pipefail
cd "$(dirname "$0")/../.."

NODE_NAME="${1:-ignite-server}"
ADDRESSES="${2:-192.168.20.120:47500..47509,192.168.20.121:47500..47509}"

if [[ ! -d target/dependency ]]; then
    mvn -B -DskipTests package
fi

exec java \
    --add-opens=java.base/jdk.internal.access=ALL-UNNAMED \
    --add-opens=java.base/jdk.internal.misc=ALL-UNNAMED \
    --add-opens=java.base/sun.nio.ch=ALL-UNNAMED \
    --add-opens=java.base/sun.util.calendar=ALL-UNNAMED \
    --add-opens=java.management/com.sun.jmx.mbeanserver=ALL-UNNAMED \
    --add-opens=jdk.internal.jvmstat/sun.jvmstat.monitor=ALL-UNNAMED \
    --add-opens=java.base/sun.reflect.generics.reflectiveObjects=ALL-UNNAMED \
    --add-opens=jdk.management/com.sun.management.internal=ALL-UNNAMED \
    --add-opens=java.base/java.io=ALL-UNNAMED \
    --add-opens=java.base/java.nio=ALL-UNNAMED \
    --add-opens=java.base/java.net=ALL-UNNAMED \
    --add-opens=java.base/java.util=ALL-UNNAMED \
    --add-opens=java.base/java.util.concurrent=ALL-UNNAMED \
    --add-opens=java.base/java.util.concurrent.locks=ALL-UNNAMED \
    --add-opens=java.base/java.util.concurrent.atomic=ALL-UNNAMED \
    --add-opens=java.base/java.lang=ALL-UNNAMED \
    --add-opens=java.base/java.lang.invoke=ALL-UNNAMED \
    --add-opens=java.base/java.math=ALL-UNNAMED \
    --add-opens=java.sql/java.sql=ALL-UNNAMED \
    --add-opens=java.base/java.lang.reflect=ALL-UNNAMED \
    --add-opens=java.base/java.time=ALL-UNNAMED \
    --add-opens=java.base/java.text=ALL-UNNAMED \
    --add-opens=java.management/sun.management=ALL-UNNAMED \
    --add-opens=java.desktop/java.awt.font=ALL-UNNAMED \
    -cp "target/sspr-2.0.0.jar:target/dependency/*" \
    ru.ulstu.sspr.main.Application \
    --mode server \
    --node-name "$NODE_NAME" \
    --addresses "$ADDRESSES"

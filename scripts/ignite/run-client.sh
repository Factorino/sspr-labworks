#!/usr/bin/env bash
# --- Apache Ignite Client Benchmark launcher for LXC Proxmox -----------------
# Connects as an Ignite client to server nodes on CT 120 and CT 121 and runs
# distributed Variant 20 matrix sorting with timing measurements.
# Usage: ./scripts/ignite/run-client.sh [--size 2000 | --rows 50000 --cols 1001]

set -euo pipefail
cd "$(dirname "$0")/../.."

ADDRESSES="${IGNITE_ADDRESSES:-192.168.20.120:47500..47509,192.168.20.121:47500..47509}"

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
    --mode client \
    --node-name ct120-client \
    --addresses "$ADDRESSES" \
    "$@"

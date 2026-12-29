#!/usr/bin/env bash
# --- MPJ Express 0.44 setup for Proxmox LXC nodes (CT 120 / CT 121) ----------
# Downloads official MPJ Express 0.44 into /opt/mpj (or $MPJ_HOME) and installs
# mpj.jar into local ~/.m2 so Maven and javac can compile Lab 2.4 cleanly.

set -euo pipefail

MPJ_VERSION="0.44"
MPJ_ARCHIVE="mpj-v0_44.tar.gz"
MPJ_URL="https://sourceforge.net/projects/mpjexpress/files/releases/${MPJ_ARCHIVE}/download"
INSTALL_ROOT="${MPJ_HOME:-$HOME/mpj-v0_44}"

if [[ ! -f "${INSTALL_ROOT}/lib/mpj.jar" ]]; then
    echo "Downloading MPJ Express ${MPJ_VERSION}..."
    TMP_ARCHIVE="/tmp/${MPJ_ARCHIVE}"
    curl -fsSL "$MPJ_URL" -o "$TMP_ARCHIVE"
    mkdir -p "$(dirname "$INSTALL_ROOT")"
    tar -xzf "$TMP_ARCHIVE" -C "$(dirname "$INSTALL_ROOT")"
    rm -f "$TMP_ARCHIVE"
fi

echo "MPJ Express ready at: ${INSTALL_ROOT}"

if command -v mvn >/dev/null 2>&1; then
    mvn -B install:install-file \
        -Dfile="${INSTALL_ROOT}/lib/mpj.jar" \
        -DgroupId=mpj \
        -DartifactId=mpj \
        -Dversion="${MPJ_VERSION}" \
        -Dpackaging=jar
else
    M2_DIR="${HOME}/.m2/repository/mpj/mpj/${MPJ_VERSION}"
    mkdir -p "$M2_DIR"
    cp "${INSTALL_ROOT}/lib/mpj.jar" "${M2_DIR}/mpj-${MPJ_VERSION}.jar"
    cat > "${M2_DIR}/mpj-${MPJ_VERSION}.pom" <<EOF
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0">
    <modelVersion>4.0.0</modelVersion>
    <groupId>mpj</groupId>
    <artifactId>mpj</artifactId>
    <version>${MPJ_VERSION}</version>
</project>
EOF
    echo "Installed mpj-${MPJ_VERSION}.jar into ${M2_DIR}"
fi

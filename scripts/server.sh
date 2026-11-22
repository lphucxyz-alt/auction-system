#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mvn -B -ntp -pl server compile exec:java -Dexec.mainClass="com.auction.server.ServerMain"

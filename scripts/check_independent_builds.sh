#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
source scripts/env.sh

python3 scripts/check_architecture.py

project_root="$PWD"
build_root="$(mktemp -d)"
trap 'rm -rf "$build_root"' EXIT

# Install the parent POM only so standalone module copies resolve parent metadata
# without copying sibling modules or the root reactor directory.
mvn "${AUCTION_MAVEN_ARGS[@]}" -B -ntp -N install -DskipTests -Dcheckstyle.skip=true -Djacoco.skip=true

# 1. Verify common builds and passes its tests completely standalone.
mkdir -p "$build_root/common"
cp "$project_root/common/pom.xml" "$build_root/common/pom.xml"
cp -R "$project_root/common/src" "$build_root/common/src"
mvn "${AUCTION_MAVEN_ARGS[@]}" -B -ntp -f "$build_root/common/pom.xml" clean install
rm -rf "$build_root/common"

# 2. Verify server and client each build and pass tests in isolation without the sibling app.
for app in server client; do
  mkdir -p "$build_root/$app"
  cp "$project_root/$app/pom.xml" "$build_root/$app/pom.xml"
  cp -R "$project_root/$app/src" "$build_root/$app/src"
  # Only this application's source and POM are copied. No root POM, sibling or target.
  mvn "${AUCTION_MAVEN_ARGS[@]}" -B -ntp -f "$build_root/$app/pom.xml" clean verify
  rm -rf "$build_root/$app"
done

echo "PASS: common, server, and client each built and verified independently in isolated directories"

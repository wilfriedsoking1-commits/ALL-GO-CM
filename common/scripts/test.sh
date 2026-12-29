#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
mkdir -p common/build
mapfile -t sources < <(find common/src/main/java common/src/test/java -name '*.java' -print)
javac --release 17 -encoding UTF-8 -d common/build "${sources[@]}"
java -cp common/build cm.allgo.NetworkSecurityTests
java -cp common/build cm.allgo.SecurityComponentsTests

#!/usr/bin/env bash
# Compiles every source file into build/classes.
set -euo pipefail
cd "$(dirname "$0")"
rm -rf build/classes && mkdir -p build/classes
find src -name '*.java' > build/sources.txt
javac -encoding UTF-8 -Xlint:all -d build/classes @build/sources.txt
echo "Build OK"

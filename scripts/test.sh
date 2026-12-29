#!/usr/bin/env bash
# Compiles the program and runs all tests.
set -euo pipefail
cd "$(dirname "$0")/.."
./build.sh
mkdir -p build/test
javac -encoding UTF-8 -Xlint:all -cp build/classes -d build/test test/minivcs/*.java
java -cp build/classes:build/test minivcs.SelfTest

#!/usr/bin/env bash
# Measures the critical operations and prints the table for the design report.
set -euo pipefail
cd "$(dirname "$0")/.."
./build.sh
mkdir -p build/bench
javac -encoding UTF-8 -Xlint:all -cp build/classes -d build/bench bench/minivcs/Benchmark.java
java -cp build/classes:build/bench minivcs.Benchmark

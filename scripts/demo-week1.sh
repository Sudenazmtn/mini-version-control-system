#!/usr/bin/env bash
# Week 1 demo: init, add, commit, status, log, checkout of an old version.
# Usage: ./build.sh && scripts/demo-week1.sh
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
vcs() { "$ROOT/minivcs" "$@" 2>&1 | grep -v -e JAVA_TOOL_OPTIONS -e _JAVA_OPTIONS; }
cd "$(mktemp -d)"

echo "== init";                    vcs init
echo "hello" > a.txt; printf "line1\nline2\n" > b.txt
echo "== status (untracked)";      vcs status
echo "== add + commit";            vcs add a.txt b.txt; vcs commit -m "first version" --author Sudenaz
echo "hello world" > a.txt
echo "== status (modified)";       vcs status
echo "== add + commit";            vcs add a.txt; vcs commit -m "update a.txt" --author Melike
echo "== log";                     vcs log
FIRST=$(vcs log | grep '^version' | tail -1 | cut -c9-16)
echo "== checkout first version";  vcs checkout "$FIRST"; cat a.txt
echo "== back to main";            vcs checkout main; cat a.txt
echo "== delete a file";           rm b.txt; vcs status; vcs add b.txt; vcs commit -m "remove b.txt"; ls
echo "== invalid input";           vcs add missing.txt; vcs checkout nope; vcs commit; vcs frobnicate | head -1

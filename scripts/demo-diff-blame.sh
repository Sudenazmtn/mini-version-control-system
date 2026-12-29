#!/usr/bin/env bash
# diff, line-level merge, blame, history filters and folders.
# Usage: ./build.sh && scripts/demo-diff-blame.sh
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
vcs() { "$ROOT/minivcs" "$@" 2>&1 | grep -v -e JAVA_TOOL_OPTIONS -e _JAVA_OPTIONS; }
cd "$(mktemp -d)"

echo "== first version, with a folder"; vcs init; mkdir notes
printf 'apple\nbread\nmilk\n' > list.txt; echo "call Ann" > notes/todo.txt
vcs add .; vcs commit -m "first list" --author Sudenaz; vcs branch party
echo "== diff: last version and working area"; printf 'apple\nbread\nmilk\neggs\n' > list.txt; vcs diff list.txt
vcs add list.txt; vcs commit -m "add eggs" --author Sudenaz
echo "== another branch changes another line"; vcs checkout party; printf 'cake\nbread\nmilk\n' > list.txt
vcs add list.txt; vcs commit -m "party cake" --author Melike
echo "== diff: two versions"; vcs diff list.txt main party
echo "== merge without a conflict"; vcs checkout main; vcs merge party --author Sudenaz; cat list.txt
echo "== blame"; vcs blame list.txt
echo "== history filters"; vcs log --author Melike; vcs log --file notes/todo.txt
echo "== invalid input"; vcs diff nope.txt; vcs log --since yesterday; vcs blame nope.txt

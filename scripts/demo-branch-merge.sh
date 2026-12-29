#!/usr/bin/env bash
# Branch / merge / undo demo: divergence, conflict, fast-forward, undo and redo, tamper detection.
# Usage: ./build.sh && scripts/demo-branch-merge.sh
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
vcs() { "$ROOT/minivcs" "$@" 2>&1 | grep -v -e JAVA_TOOL_OPTIONS -e _JAVA_OPTIONS; }
cd "$(mktemp -d)"

echo "== first version";          vcs init; printf "a\nb\n" > f.txt; echo x > g.txt
vcs add f.txt g.txt; vcs commit -m "v1" --author Sudenaz
echo "== branch";                 vcs branch feature; vcs branch
echo "== edit on main";           printf "a\nMAIN\n" > f.txt; vcs add f.txt; vcs commit -m "main edit"
echo "== edit on feature";        vcs checkout feature; printf "a\nFEATURE\n" > f.txt; echo new > h.txt
vcs add f.txt h.txt; vcs commit -m "feature edit" --author Melike
echo "== graph";                  vcs log --graph
echo "== merge with conflict";    vcs checkout main; echo 2 | vcs merge feature; cat f.txt; ls
echo "== graph after merge";      vcs log --graph
echo "== aborted merge changes nothing"; vcs undo >/dev/null; echo q | vcs merge feature; vcs log --graph | head -1; vcs redo
echo "== undo 2 / redo 2";        vcs undo 2; cat f.txt; vcs redo 2; cat f.txt
echo "== new operation clears redo"; vcs undo; vcs branch tmp; vcs redo; vcs undo; vcs redo
echo "== fast-forward";           vcs checkout feature; vcs branch hotfix; vcs checkout hotfix
echo q > q.txt; vcs add q.txt; vcs commit -m "hotfix"; vcs checkout feature; vcs merge hotfix; vcs merge hotfix
echo "== invalid input";          vcs merge nope; vcs branch -d feature; vcs branch "bad name"; vcs undo zero; vcs log --oops
echo "== tampering is detected";  sed -i 's/\tv1$/\tv1 (edited)/' .minivcs/state.txt; vcs status

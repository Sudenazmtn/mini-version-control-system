# minivcs — Mini Version Control System

Data Structures and Algorithms course project (Project 3). A small version control system in
Java: record versions of text files, move through history, branch, merge, and undo.
Every data structure is written from scratch; the Java library is used only for plain arrays
and file input/output.

## Build and run

Windows:

```
build.bat
cd C:\some\test-folder
C:\path\to\mini-version-control-system\minivcs.bat init
```

Linux / macOS / Git Bash:

```
./build.sh
cd /some/test-folder
/path/to/mini-version-control-system/minivcs init
```

Run the program in a separate test folder, not in the project folder. `minivcs help` lists all
commands. The demos in `scripts/` run complete scenarios (`scripts/demo-week1.sh`,
`scripts/demo-branch-merge.sh`).

## Commands

| Command | What it does |
| --- | --- |
| `init` | Create an empty repository in this folder |
| `add <file>...` | Mark changed, new or deleted files for recording |
| `unstage <file>...` | Cancel the marking |
| `commit -m <message> [--author <name>]` | Record the marked files as a new version |
| `status` | Show marked, modified, deleted and untracked files |
| `log [<version>] [--graph]` | Show history; `--graph` shows all branches |
| `checkout <branch \| version>` | Switch branch or restore an older version |
| `branch [<name> \| -d <name>]` | List, create or delete branches |
| `merge <branch> [--author <name>]` | Merge a branch into the current one |
| `diff <file> [<version> [<version>]]` | Line differences (in progress) |
| `undo [<steps>]` / `redo [<steps>]` | Undo or redo repository operations |
| `blame <file>` | Author of each line (bonus, in progress) |

## Source layout

| Package | Contents | Owner |
| --- | --- | --- |
| `minivcs.ds` | `HashTable`, `DynArray`, `Stack`, `StringSet` | Sudenaz |
| `minivcs.ds` | `Sorter` (merge sort) | Melike |
| `minivcs.util` | `Sha1` | Sudenaz |
| `minivcs.core` | Repository model and operations: `Repository`, `Commit`, `ObjectStore`, `Refs`, `StagingArea`, `Workspace`, `Ancestry`, `Merger`, `UndoHistory`, `RepositoryStore` | Sudenaz |
| `minivcs.diff` | Line diff and line-level three-way merge (`Merge3`) | Melike |
| `minivcs.cli` | `Main`, argument parsing, command registry, console conflict prompt | Melike |
| `minivcs.cli.commands` | One class per command | Melike (diff, blame); Sudenaz (branch, merge, undo, redo) |

Layers depend downwards only: `cli` → `core` → `diff`, `util`, `ds`. The core never prints; it
returns results and throws `VcsException` with a message the CLI shows as it is.

## Main design decisions

- **Content-addressed storage.** File contents and versions are stored under their SHA-1. An
  unchanged file maps to the blob that already exists, so it is stored once. A version's id is the
  hash of its content, so a version altered after recording is detected when the repository loads.
- **Hash tables everywhere a name is looked up** (files, branches, versions, marked files): O(1)
  on average, so `add` and `status` stay fast with thousands of files.
- **Version graph with generation numbers.** Each version stores the length of its longest path
  to the first version. Ancestor searches stop as soon as they go below the generation they look
  for.
- **Merge is planned before it is applied.** The merged tree is computed completely first; only
  then does anything change, so a failed or aborted merge leaves the repository untouched.
- **Undo/redo with two stacks** of repository states (branches, HEAD, marked files). Versions are
  immutable, so restoring the pointers is enough.
- **Single text state file** (`.minivcs/state.txt`), written to a temporary file and renamed, so an
  interrupted save never corrupts it.

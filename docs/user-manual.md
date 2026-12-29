# User Manual: Mini Version Control System

This program saves versions of the text files in a folder. You can go back to an old version, work in parallel on branches, merge them, compare versions and undo operations.

## 1. Installation

You need the Java Development Kit (JDK) 11 or newer. Check it with `javac -version`.

| System | Build the program | Run the program |
| --- | --- | --- |
| Windows | `build.bat` | `C:\path\to\minivcs.bat <command>` |
| Linux, macOS, Git Bash | `./build.sh` | `/path/to/minivcs <command>` |

Run the program in the folder that has your files. Use a separate folder, not the folder of the program. In this manual we write only `minivcs`.

`minivcs help` shows all commands.

## 2. Create a repository

```
minivcs init
```

The program makes a hidden folder `.minivcs`. Do not change the files in it.

To load a saved repository, for example our test data:

```
minivcs init --from C:\path\to\testdata\sample-state.txt
```

To save a copy of your repository, copy the file `.minivcs/state.txt`.

## 3. Record versions

```
minivcs status                                   what changed?
minivcs add list.txt                             mark one file
minivcs add notes                                mark all files in a folder
minivcs add .                                    mark everything
minivcs unstage list.txt                         cancel the marking
minivcs commit -m "first list" --author Sudenaz  record a new version
```

- If you deleted a file, use `add` with its name. The next version will not have it.
- `add` takes the file as it is now. If you change the file again, use `add` again.
- Without `--author`, the program uses the user name of the computer.
- Files with a name that starts with `.` are not tracked.

## 4. Look at the history

```
minivcs log                        history of the current branch
minivcs log party                  history of another branch or version
minivcs log --graph                all branches
minivcs log --author Melike        only the versions of one author
minivcs log --since 2026-12-01 --until 2026-12-31
minivcs log --file notes/todo.txt  only versions that changed this file
```

Every version has an id with 40 characters. You can write only the first characters, at least 4, for example `90f3a25e`.

## 5. Go back to an old version

```
minivcs checkout 90f3a25e          the files become as they were in this version
minivcs checkout main              return to the newest version of main
```

The program refuses if you have changes that you did not record. In an old version you can look around, but you cannot commit. Go to a branch first.

## 6. Branches and merging

```
minivcs branch                     list the branches (* is the current one)
minivcs branch party               create a branch here
minivcs checkout party             switch to it
minivcs branch -d party            delete it (you must be on another branch)
minivcs merge party                merge party into the current branch
```

If both branches changed the same part of a file, the program shows both contents:

```
CONFLICT in recipes/cake.txt: both branches changed the same part.
----- ours (current branch) -----
oat milk
----- theirs (vegan) -----
soy milk
Keep which version of recipes/cake.txt? [1 = ours, 2 = theirs, q = abort]:
```

Type `1`, `2` or `q`. With `q`, the merge is cancelled and nothing changes.

## 7. Compare files

```
minivcs diff list.txt              last version and your file now
minivcs diff list.txt 90f3a25e     an old version and your file now
minivcs diff list.txt main party   two versions or branches
```

```
    1     1   apple
    2     2   bread
    3       - milk
          3 + eggs
1 added, 1 removed, 2 unchanged
```

The first number is the line in the old file, the second is the line in the new file. `-` is a removed line and `+` is an added line.

## 8. Who wrote this line?

```
minivcs blame list.txt
```

```
b187b80e Melike          1  cake
90f3a25e Sudenaz         2  bread
```

## 9. Undo and redo

```
minivcs undo                       undo the last operation
minivcs undo 3                     undo the last three operations
minivcs redo                       redo the last undone operation
```

You can undo `add`, `unstage`, `commit`, `checkout`, `branch` and `merge`. After a new operation, you cannot redo the old ones.

Undoing `add` or `commit` does not change your files. If your files have changes that would be lost, the program stops and does not overwrite them.

## 10. Messages

| Message | What to do |
| --- | --- |
| `Not a repository. Run 'init' first.` | You are in the wrong folder, or you did not use `init`. |
| `You have unrecorded changes.` | Use `add` and `commit`, or change the files back. |
| `Untracked file would be overwritten` | Move this file or record it first. |
| `HEAD is detached` | Go to a branch with `checkout main`. |
| `'...' matches more than one version` | Write more characters of the id. |
| `The repository is damaged` | Someone changed `.minivcs/state.txt`. Use a copy. |

## 11. Limits

- Only text files (UTF-8). Pictures and other binary files will be damaged.
- Empty folders are not saved.
- With very many files (100,000), every command takes several seconds.

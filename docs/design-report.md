# Design Report: Mini Version Control System

Data Structures and Algorithms course, Project 3. Sudenaz Metin and Melike.

We store every file and every version under the hash of its content, and we find everything by name with our own hash table.

- Sections 1 to 8: the repository, history, branches, merge, undo and redo.
- Sections 9 to 11: diff, line-level merge, blame and folders.
- Section 12: measured results.

Letters used in the cost tables:

- **F**: number of tracked files. **S**: total size of these files.
- **V**: number of versions. **E**: number of parent links between versions.
- **b**: number of branches. **m**: number of marked files.
- **R**: size of the saved state file.
- **N**, **M**: number of lines of the two files in a diff. **D**: number of added and removed lines.

## 1. Data structures

We wrote all data structures ourselves. The most important one is the hash table, because almost every operation starts with a search by name.

| Structure | Where we use it | Best | Average | Worst | Space |
| --- | --- | --- | --- | --- | --- |
| `HashTable` (get, put, remove) | Files, versions, branches, marked files | O(1) | O(1) | O(n) | O(n) |
| `DynArray` (add at the end) | Lists of files and versions | O(1) | O(1) | O(n) when it grows | O(n) |
| `Stack` (push, pop) | Undo, redo, graph search | O(1) | O(1) | O(n) when it grows | O(n) |
| `StringSet` (add, contains) | Visited versions in a search | O(1) | O(1) | O(n) | O(n) |

In this table, n is the number of items in the structure.

**How the hash table works.** Each bucket has a linked list. If two keys go to the same bucket, both stay in that list. When the table is more than 75% full, we double the number of buckets. This keeps the lists short. The worst case happens only if all keys go to the same bucket.

**Alternatives we rejected**

- **Balanced search tree instead of a hash table:** a search takes O(log n). It keeps keys in order, but we need this order only when we print a list or compute an id. We sort the keys at that moment.
- **Linked list instead of a dynamic array:** getting an item by its position takes O(n).
- **Recursion instead of our own stack:** a very long history can cause a stack overflow error in Java.

## 2. Working area: add, unstage, status

Marked files are in a hash table: file name → id of the file content. If a file is marked for removal, we store a special value instead of an id.

**Why we chose it.** We often ask “is this file marked?”. A hash table answers this in O(1) on average, even with thousands of files.

| Operation | Best | Average | Worst | Extra space |
| --- | --- | --- | --- | --- |
| `add` one file of size L | O(L + b + m) | O(L + b + m) | O(L + F + b + m) | O(L + b + m) |
| `unstage` one file | O(b + m) | O(b + m) | O(b + m) | O(b + m) |
| `status` | O(S + F log F) | O(S + F log F) | O(S + F²) if all names collide | O(F) + the largest file |

The `b + m` part comes from undo: before each change, we copy the branches and the marked files. We also assume that all files in the folder are tracked.

**How status works.** We read each tracked file and compute its hash. If the hash is different from the saved one, the file was modified. Then we look for files in the folder that we do not track.

**Alternatives we rejected**

- **An array of marked files:** checking one file takes O(m), so checking all files takes O(F × m).
- **Comparing the full text of files:** we also have to read the old text. With hashes, we compare only two short ids.
- **Checking only the modification time of a file:** this is faster, but it can miss a change. We preferred the correct result. The price is that `status` reads every tracked file.

## 3. Recording versions: commit

A version has a file table (file name → content id), its parents, an author, a time and a message. We never change a version after we record it.

**The id of a version.** We join all this information in one text and compute its SHA-1 hash. This hash is the id. If someone changes the message or a file later, the hash does not match the id any more. We check this every time we load the repository.

| Operation | Best | Average | Worst | Extra space |
| --- | --- | --- | --- | --- |
| `commit` | O(F log F) | O(F log F) | O(F²) if all names collide | O(F) for the new file table |
| Find a version by full id | O(1) | O(1) | O(V) | O(1) |
| Find a version by short id | O(V) | O(V) | O(V) | O(V) |

`commit` copies the file table and sorts the file names. We sort them because the same files must always give the same id.

**How we save storage.** We store each file content once, under its hash. If a file did not change, the new version uses the same content id. We do not copy the text again.

**The price of this decision**

- Every version still has its own file table, so it needs O(F) space even for a small change.
- If one line changes, we store the whole file again.
- We do not delete contents that no version uses.
- Two different files could have the same SHA-1 hash. By accident this is almost impossible, but attackers can create such files on purpose. For this project we accept the risk.

**Alternatives we rejected**

- **Copy all files in every version:** simple, but it needs O(S) space for each version.
- **Store only the changed lines:** it needs less space. But to read an old version, we must apply many changes one by one.
- **Use numbers (1, 2, 3) as ids:** a number cannot show that a version was changed.

## 4. History

Versions make a directed acyclic graph (DAG). Each version points to its parents. The first version has no parent, and a merge version has two parents.

**Generation number.** The first version has generation 0. Every other version has the largest generation of its parents + 1. So an ancestor always has a smaller generation than its descendants.

| Operation | Best | Average | Worst | Extra space |
| --- | --- | --- | --- | --- |
| `log` (h versions in the list) | O(h log h) | O(h log h) | O(V log V) | O(h) |
| `log --graph` | O(V log V) | O(V log V) | O(V log V) | O(V) |
| `checkout` | O(S + F log F) | O(S + F log F) | O(S + F²) if all names collide | O(F) + the largest file |
| Is A an ancestor of B? | O(1) | Only versions newer than A | O(V + E) | O(V) |
| Closest common ancestor | O(V + E) | O(V + E) | O(V + E) | O(V) |

The graph costs assume that the hash table searches are O(1).

**Is A an ancestor of B?** We start from B and go back to the parents. When we reach a version with the same or a smaller generation than A, we stop on that path, because A cannot be behind it. If A is newer than B, the answer is “no” immediately. So we usually do not walk the whole history.

**Closest common ancestor.** First we put all ancestors of A in a set. Then we go back from B. When we find a version that is in the set, we stop on that path. At the end, we choose the version with the largest generation.

**Log.** We collect all ancestors of the version, also the ones that came with a merge. Then we sort them, newest first. The user can filter them by author, date or file.

**Checkout.** First we check that there are no unrecorded changes. Then we write only the files that are different and delete the files that are not in the target version.

**Alternatives we rejected**

- **A simple list of versions:** it cannot show branches or a version with two parents.
- **Search without generation numbers:** when the answer is “no”, it must visit all ancestors of B.
- **Save all ancestors in every version:** the answer takes O(1), but it needs O(V²) space.

## 5. Branches

A branch is only a name that points to a version. We keep branches in a hash table: branch name → version id. HEAD shows the branch we are on now.

**Why we chose it.** When we commit, only the current branch moves to the new version. Other branches do not change. So two branches can grow independently, and they share the old history.

| Operation | Best | Average | Worst | Extra space |
| --- | --- | --- | --- | --- |
| Find a branch | O(1) | O(1) | O(b) | O(1) |
| Create or delete a branch | O(b + m) | O(b + m) | O(b² + m²) if all names collide | O(b + m) |
| List branches | O(b log b) | O(b log b) | O(b²) if all names collide | O(b) |

Changing the pointer itself is O(1) on average. The `b + m` part is the copy that we save for undo.

**Alternative we rejected**

- **A separate copy of the history for each branch:** creating a branch takes O(V) time and space, and the same versions are stored many times.

## 6. Merge

We compute the full result of a merge first, and change the repository only at the end. So a failed or cancelled merge changes nothing.

There are three cases:

1. **Already up to date:** the other branch is an ancestor of the current branch. We do nothing.
2. **Fast-forward:** the current branch is an ancestor of the other branch. We only move the current branch forward.
3. **Three-way merge:** we find the closest common ancestor (base) and compare three versions of each file. The new version has two parents.

| What happened to the file | Result |
| --- | --- |
| Both branches have the same content | Keep it |
| Only the other branch changed it | Take the other branch’s file |
| Only our branch changed it | Keep our file |
| Both changed it in different ways | Merge the file line by line (section 9). Ask the user only about the parts that both changed |

| Case | Best | Average | Worst | Extra space |
| --- | --- | --- | --- | --- |
| Fast-forward | O(S + F log F) | O(S + F log F) | O(S + F² + V + E) | O(F + V) + the largest file |
| Three-way merge | O(S + F log F + V + E) | O(S + F log F + V + E) | O(S + F² + V + E) | O(F + V) + contents in conflict |

The `S` part comes from `status`: before a merge, we check that there are no unrecorded changes. The `F²` part happens only if all names collide in the hash table. The cost of the line-level merge is in section 9.

**Alternatives we rejected**

- **Compare only the two branches, without the base:** we cannot know which side changed a file, so every difference becomes a conflict.
- **Write files during the merge:** if the merge stops in the middle, the repository stays in a mixed state.

## 7. Undo and redo

We use two stacks. Before each operation, we save a small copy of the state: branches, HEAD and marked files.

- **Undo:** take the last state from the undo stack and put the current state on the redo stack.
- **Redo:** do the opposite.
- **New operation:** clear the redo stack. So the undone operations cannot be redone.

`undo 3` undoes three steps. We save after each step. If a step fails, the earlier steps stay correct.

**Why we chose it.** The last operation must be undone first, and a stack works exactly like this. We do not copy versions or file contents, because they never change.

| Operation | Best | Average | Worst | Extra space |
| --- | --- | --- | --- | --- |
| Undo or redo of `add`, `unstage`, `commit`, `branch` | O(b + m) | O(b + m) | O(b² + m²) if all names collide | O(b + m) |
| Undo or redo of `checkout`, `merge` | O(S + F log F) | O(S + F log F) | O(S + F²) if all names collide | O(F + b + m) + the largest file |

`checkout` and `merge` also change the files in the folder, so undo must write these files again. If the user has unrecorded changes in the files, undo stops and does not overwrite them.

The undo history has no limit. After k operations it needs O(k × (b + m)) space.

**Alternatives we rejected**

- **Write a reverse operation for each command:** every command needs extra code, and one mistake can break the state.
- **Copy the whole repository before each operation:** simple, but it needs too much space.

## 8. Saving and loading

The whole repository is in one text file: `.minivcs/state.txt`. Each line is one record, for example a branch, a file content or a version.

| Operation | Best | Average | Worst | Extra space |
| --- | --- | --- | --- | --- |
| Load | O(R log F) | O(R log F) | O(R²) if all keys collide | O(R) |
| Save | O(R log F) | O(R log F) | O(R²) if all keys collide | O(R) |

The `log F` part comes from sorting the file names of each version.

**This cost is added to every command.** Each command loads the file first. Commands that can change the repository also save it at the end. So even a small command, like creating a branch, becomes slower when the repository grows. This is the biggest weakness of our design.

**Safe saving.** We write a temporary file first and then rename it. If the program stops while saving, the old file is still there.

**Checks when loading.** We compute all ids again and check that all parents and contents exist. If something is wrong, the program shows a clear error message.

**Loading test data.** `init --from <file>` creates a repository from a saved state file and writes its files. So another person can repeat our results.

**Alternative we rejected**

- **One file for each content and version, like Git:** it is faster for a large repository, because we write only new objects. But it creates thousands of small files, and one text file is easier to check and to share with the test data.

## 9. Diff and line-level merge

### Diff

We use the algorithm of Myers. It always finds the smallest difference.

Think of a grid. The old lines are on one side and the new lines are on the other side. We walk from the top left corner to the bottom right corner:

- a step to the right removes an old line,
- a step down adds a new line,
- a diagonal step keeps a line that is the same in both files.

Diagonal steps are free. So the path with the fewest other steps is the smallest diff.

**How it works**

1. We give a number to every different line, with a hash table. Comparing two numbers is faster than comparing two texts.
2. We leave out the lines that exist in only one file. They are always added or removed.
3. We search from both corners at the same time. When the two searches meet, we cut the problem into two smaller parts and solve them in the same way. This is divide and conquer.

| Operation | Best | Average | Worst | Extra space |
| --- | --- | --- | --- | --- |
| Diff | O(N + M) if the files are equal | O(N + M + D²) | O((N + M) × D) | O(N + M) |

These costs assume that the hash table searches are O(1). If two files are similar, D is small. Then the time grows almost linearly with the number of lines. If the files have the same lines in a very different order, D is large and the diff is slow.

**Alternatives we rejected**

- **The LCS table (dynamic programming):** it also finds the smallest diff, but it always needs O(N × M) time and space. For two files with 100,000 lines, the table has 10 billion cells.
- **Comparing line 1 with line 1, line 2 with line 2:** it is O(N), but if we add one line at the top, every line looks changed.

### Line-level merge

We compare the base file with both sides. Lines that did not change on both sides cut the file into parts. Then we look at each part:

- If only one side changed it, we take that side.
- If both sides made the same change, we take it once.
- If both sides changed it in different ways, it is a conflict. The user sees only this part and chooses one side.

The other changes of both sides are always kept. If the two sides change lines next to each other, with no unchanged line between them, we also ask the user.

| Operation | Best | Average | Worst | Extra space |
| --- | --- | --- | --- | --- |
| Line-level merge of one file | O(N + M) | Two diffs + O(N + M) | Two diffs + O(N + M) | O(N + M) |

**Alternative we rejected**

- **Choosing the whole file in every conflict:** it is simple, but the user loses the good changes of the other side.

## 10. Blame (bonus)

Blame shows the version and the author that introduced each line.

We start with all lines at the newest version. We compare the file with the same file in the parent version. Lines that the parent also has move to the parent. Lines that the parent does not have were introduced here. We visit the version with the largest generation first, so we visit every version only once.

| Operation | Best | Average | Worst | Extra space |
| --- | --- | --- | --- | --- |
| Blame | One diff, if the last version wrote all lines | One diff for each version that changed the file | One diff for each parent link, + O(V × w) | O(N × w) |

Here **w** is the number of versions that wait for a visit at the same time. It is usually small, because it depends on the number of parallel branches.

**Alternative we rejected**

- **Saving the author of every line in every version:** blame becomes very fast, but we must store the same information again in each version.

## 11. Folders (bonus)

The name of a file is its path, for example `notes/todo.txt`. The file table of a version stores this path, so the version also keeps the folder structure. When we restore a version, we create the missing folders and delete the empty ones.

**Why we chose it.** The hash table and the rest of the program did not need to change. Finding a file is still O(1) on average.

**The price.** Git does not track empty folders, and our program does not track them either. We also do not allow a file and a folder with the same name in one version.

**Alternative we rejected**

- **A separate tree object for each folder, like Git:** a folder that did not change is stored only once, so it needs less space. But every search must go through all folders of the path, and the code is longer.

## 12. Measured results

We measured the operations with `scripts/benchmark.sh`. Each value is the median of 5 runs, in milliseconds, after 3 runs that we did not count. All rows except "Save" and "Load" are without the load and save time.

Computer: cloud server, Intel Xeon 2.10 GHz, 2 processors, 7 GB memory, Linux, Java 21.

| Operation | Input size | 1,000 | 10,000 | 100,000 |
| --- | --- | --- | --- | --- |
| Hash table search (one key) | keys | 0.000025 | 0.000034 | 0.000089 |
| add (one file) | tracked files | 0.0310 | 0.0123 | 0.0100 |
| status | tracked files | 6.5 | 60.5 | 709 |
| commit (one changed file) | tracked files | 0.6741 | 7.0 | 126 |
| Undo of a commit | tracked files | 0.0064 | 0.0068 | 0.0189 |
| Save the repository | tracked files | 8.2 | 132 | 2064 |
| Load the repository | tracked files | 25.7 | 388 | 5772 |
| log | versions | 0.5771 | 6.9 | 125 |
| Ancestor check, 3 versions back | versions | 0.000724 | 0.000632 | 0.000607 |
| Ancestor check, first version | versions | 0.1788 | 2.2 | 51.7 |
| Closest common ancestor | versions | 0.4131 | 3.8 | 77.3 |
| diff, 10 changed lines | lines | 0.2989 | 2.4 | 27.7 |
| diff, 1% changed lines | lines | 0.2691 | 2.3 | 42.3 |
| merge, one file, 2 changes | lines | 1.5 | 6.4 | 63.1 |

**What we see**

- **Hash table search:** the table is 100 times larger, but a search takes only about 3.5 times longer. The number of steps stays the same (O(1)). The difference comes from the memory: a large table does not fit in the fast cache of the processor.
- **`add` one file:** the time does not grow with the number of files. The first column is even slower, because the times are very small and Java is still optimizing the code.
- **`status`:** 10 times more files need about 10 times more time. This agrees with O(S + F log F). Reading the files takes most of the time, so we cannot see the `log F` part.
- **`commit`:** 10 times more files need 10 to 18 times more time. The theory is O(F log F). The last step is a little slower than the theory because of the processor cache.
- **Undo of a commit:** almost no time. We only move the pointers, we do not copy the files.
- **Save and load:** they grow a little faster than 10 times. With 100,000 files, loading takes about 6 seconds, and every command has to load. This is the biggest weakness of our design (section 8).
- **Ancestor check:** if A is close to B, the time is the same for 1,000 and 100,000 versions. The generation number stops the search early. If A is the first version, we must walk the whole history, so the time grows.
- **Closest common ancestor:** it grows with the number of versions, as in the theory: O(V + E).
- **Diff:** it grows about 10 times. 10 changed lines and 1% changed lines take almost the same time. In our test, every changed line is new, so step 2 of the algorithm removes it before the search.

### How we tested

`scripts/test.sh` runs all tests. The most important ones:

- 60,000 random diffs: the result is correct and as small as the result of the LCS table.
- Random operations: we undo all of them and redo all of them, and compare every state.
- A cancelled merge changes nothing.

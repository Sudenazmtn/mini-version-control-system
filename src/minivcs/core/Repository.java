package minivcs.core;

import java.io.File;
import java.util.Objects;

import minivcs.ds.DynArray;
import minivcs.ds.HashTable;
import minivcs.ds.Sorter;
import minivcs.ds.StringSet;

/**
 * A repository: the recorded versions plus the working area they describe. This is the only
 * public entry point to the core; it prints nothing and returns results to the caller.
 *
 * <p>Every public method either answers a question or performs one repository operation.
 * Operations check everything they need before changing anything, so a failing operation leaves
 * the repository as it was, and each operation that changes something can be undone.
 * Nothing reaches the disk until {@link #save()}, except the working files that checkout,
 * merge, undo and redo rewrite.
 */
public final class Repository {
    /** Folder inside the working area where the repository keeps its state. */
    public static final String METADATA_DIR = ".minivcs";

    private static final String BRANCH_NAME_PATTERN = "[A-Za-z0-9_.-]+(/[A-Za-z0-9_.-]+)*";

    private final Workspace workspace;
    private final ObjectStore store;
    private final UndoHistory history;
    private Refs refs;
    private StagingArea index;

    Repository(Workspace workspace, ObjectStore store, Refs refs, StagingArea index, UndoHistory history) {
        this.workspace = workspace;
        this.store = store;
        this.refs = refs;
        this.index = index;
        this.history = history;
    }

    // ------------------------------------------------------------------------------ lifecycle

    /** Creates an empty repository in {@code root}. Returns false if there already is one. */
    public static boolean init(File root) {
        Workspace workspace = new Workspace(root);
        if (RepositoryStore.exists(workspace)) return false;
        new Repository(workspace, new ObjectStore(), new Refs(), new StagingArea(), new UndoHistory()).save();
        return true;
    }

    /**
     * Creates a repository in {@code root} from a saved state file of another one, and writes the
     * files of its current version. Returns false if there already is a repository.
     */
    public static boolean initFrom(File root, File savedState) {
        Workspace workspace = new Workspace(root);
        if (RepositoryStore.exists(workspace)) return false;
        if (!savedState.isFile()) throw new VcsException("No such file: " + savedState);
        Repository repo = RepositoryStore.load(workspace, savedState);
        HashTable<String> empty = new HashTable<>();
        StatusReport files = new StatusReport();
        for (String name : workspace.fileNames()) files.addUntracked(name);
        repo.switchWorkingArea(empty, repo.headTree(), files);
        repo.save();
        return true;
    }

    /** Loads the repository in {@code root}, checking that no recorded version was altered. */
    public static Repository open(File root) {
        Workspace workspace = new Workspace(root);
        if (!RepositoryStore.exists(workspace)) throw new VcsException("Not a repository. Run 'init' first.");
        return RepositoryStore.load(workspace);
    }

    public void save() {
        RepositoryStore.save(this);
    }

    // -------------------------------------------------------------------------------- queries

    /** The branch HEAD is on, or null when HEAD is detached at an old version. */
    public String currentBranch() {
        return refs.currentBranch();
    }

    public boolean isDetached() {
        return refs.isDetached();
    }

    /** The version HEAD points at, or null before the first version is recorded. */
    public String headCommitId() {
        return refs.headCommitId();
    }

    public String[] branchNames() {
        return refs.branchNames();
    }

    /** The version a branch points at, or null if there is no such branch. */
    public String branchTip(String branch) {
        return refs.tipOf(branch);
    }

    /** A version by its full id, a unique prefix of at least 4 characters, or a branch name. */
    public Commit findCommit(String idOrPrefix) {
        return store.requireCommit(resolveVersion(idOrPrefix));
    }

    /**
     * Compares the working files with HEAD and the marked files.
     * O(F) file reads and hashes for F tracked files, plus O(W) for the W files in the folder.
     */
    public StatusReport status() {
        HashTable<String> head = headTree();
        StatusReport report = new StatusReport();
        for (String name : index.fileNames())
            if (!index.entryOf(name).equals(head.get(name))) report.addStaged(name);

        StringSet tracked = StringSet.of(head.keys());
        for (String name : index.fileNames()) tracked.add(name);
        for (String name : tracked.sorted()) {
            String expected = index.contains(name) ? index.entryOf(name) : head.get(name);
            if (expected.equals(StagingArea.DELETION)) continue;
            if (!workspace.exists(name)) report.addDeleted(name);
            else if (!ObjectStore.blobIdOf(workspace.read(name)).equals(expected)) report.addModified(name);
        }
        for (String name : workspace.fileNames())
            if (!tracked.contains(name)) report.addUntracked(name);
        return report;
    }

    /**
     * The history from {@code from} (null = HEAD) back to the first version: every ancestor, also
     * the ones that came in with a merge, newest generation first. Empty before the first version.
     * O(H log H) for H ancestors.
     */
    public Commit[] history(String from) {
        String id = from == null ? refs.headCommitId() : resolveVersion(from);
        if (id == null) return new Commit[0];
        return newestFirst(Ancestry.ancestorsOf(store, id).sorted());
    }

    /** The part of {@link #history(String)} that the filter accepts. */
    public Commit[] history(String from, HistoryFilter filter) {
        DynArray<Commit> kept = new DynArray<>();
        for (Commit commit : history(from)) {
            Commit parent = commit.parentCount() == 0 ? null : store.requireCommit(commit.parent(0));
            if (filter.accepts(commit, parent)) kept.add(commit);
        }
        return kept.toArray(new Commit[kept.size()]);
    }

    /** Every line of a file in a version (null = HEAD) with the version that introduced it. */
    public BlameLine[] blame(String version, String fileName) {
        String id = version == null ? refs.headCommitId() : resolveVersion(version);
        if (id == null) throw new VcsException("No versions recorded yet.");
        Commit commit = store.requireCommit(id);
        if (commit.blobOf(fileName) == null)
            throw new VcsException("No file '" + fileName + "' in version " + commit.shortId() + ".");
        return Blame.blame(store, commit, fileName);
    }

    /** Every recorded version on every branch, newest generation first. O(V log V). */
    public Commit[] allCommits() {
        return newestFirst(store.commitIds());
    }

    /** Is version {@code ancestor} an ancestor of version {@code descendant}? Ids or prefixes. */
    public boolean isAncestor(String ancestor, String descendant) {
        return Ancestry.isAncestor(store, resolveVersion(ancestor), resolveVersion(descendant));
    }

    /** The closest version both descend from, or null if their histories are unrelated. */
    public String closestCommonAncestor(String a, String b) {
        return Ancestry.closestCommonAncestor(store, resolveVersion(a), resolveVersion(b));
    }

    /**
     * Content of a file in a recorded version (null = HEAD), or null if the version does not
     * contain the file. Used by diff and blame.
     */
    public String getFileAtVersion(String version, String fileName) {
        String id = version == null ? refs.headCommitId() : resolveVersion(version);
        if (id == null) return null;
        String blobId = store.requireCommit(id).blobOf(fileName);
        return blobId == null ? null : store.blob(blobId);
    }

    /** Content of a file in the working area, or null if it does not exist. */
    public String readWorkingFile(String fileName) {
        return workspace.exists(fileName) ? workspace.read(fileName) : null;
    }

    // ----------------------------------------------------------------------------- operations

    /**
     * Marks files for the next version. A tracked file that was deleted is marked for removal.
     * The name of a folder means every visible file in it and every tracked file deleted from it.
     * All names are checked before anything is marked.
     *
     * @return the names that were marked; the others already match HEAD
     */
    public String[] add(String... names) {
        HashTable<String> head = headTree();
        String[] fileNames = expandFolders(names, head);
        for (String name : fileNames) {
            Workspace.requireTrackableName(name);
            if (!workspace.exists(name) && !head.containsKey(name))
                throw new VcsException("No such file: " + name);
        }
        UndoHistory.State before = captureState(false);
        DynArray<String> marked = new DynArray<>();
        for (String name : fileNames) {
            String entry = StagingArea.DELETION;
            String content = null;
            if (workspace.exists(name)) {
                content = workspace.read(name);
                entry = ObjectStore.blobIdOf(content);
            }
            if (entry.equals(head.get(name))) {
                index.unstage(name);
                continue;
            }
            if (content != null) store.putBlob(entry, content);
            index.stage(name, entry);
            marked.add(name);
        }
        recordIfChanged(before);
        return marked.toArray(new String[marked.size()]);
    }

    /** Cancels the marking of files. Returns the names that were marked. */
    public String[] unstage(String... fileNames) {
        UndoHistory.State before = captureState(false);
        DynArray<String> unmarked = new DynArray<>();
        for (String name : fileNames)
            if (index.unstage(name)) unmarked.add(name);
        recordIfChanged(before);
        return unmarked.toArray(new String[unmarked.size()]);
    }

    /**
     * Records the marked files as a new version on the current branch. The new tree starts as a
     * copy of HEAD's tree, so unchanged files keep pointing at their existing blobs.
     * O(F log F) for F tracked files: computing the id sorts the file names.
     */
    public Commit commit(String message, String author) {
        if (refs.isDetached())
            throw new VcsException("HEAD is detached at an old version: check out a branch before recording.");
        if (message == null || message.trim().isEmpty()) throw new VcsException("A message is required.");
        if (index.isEmpty()) throw new VcsException("Nothing is marked for recording. Use 'add' first.");

        UndoHistory.State before = captureState(false);
        HashTable<String> tree = headTree().copy();
        for (String name : index.fileNames()) {
            if (index.isDeletion(name)) tree.remove(name);
            else tree.put(name, index.entryOf(name));
        }
        requireNoFolderClash(tree);
        String parentId = refs.headCommitId();
        String[] parents = parentId == null ? new String[0] : new String[] { parentId };
        int generation = parentId == null ? 0 : store.requireCommit(parentId).generation() + 1;
        Commit commit = Commit.create(parents, generation, author, message, System.currentTimeMillis(), tree);

        store.putCommit(commit);
        refs.advanceCurrentBranch(commit.id());
        index.clear();
        recordIfChanged(before);
        return commit;
    }

    /** Restores the working area to a branch (HEAD follows it) or to a version (HEAD detached). */
    public void checkout(String target) {
        StatusReport status = status();
        requireNoUnrecordedChanges(status);
        String branch = refs.hasBranch(target) ? target : null;
        String commitId = branch != null ? refs.tipOf(branch) : store.resolveCommit(target);
        if (commitId == null) throw new VcsException("Unknown branch or version: " + target);

        UndoHistory.State before = captureState(true);
        switchWorkingArea(headTree(), treeOf(commitId), status);
        if (branch != null) refs.attach(branch);
        else refs.detach(commitId);
        index.clear();
        recordIfChanged(before);
    }

    /** Creates a branch at HEAD and returns the version it points at. */
    public String createBranch(String name) {
        if (!name.matches(BRANCH_NAME_PATTERN))
            throw new VcsException("Invalid branch name '" + name + "': use letters, digits, '.', '_', '-' and '/'.");
        if (refs.hasBranch(name)) throw new VcsException("A branch named '" + name + "' already exists.");
        String tip = refs.headCommitId();
        if (tip == null) throw new VcsException("Record a version first: there is nothing to branch from.");

        UndoHistory.State before = captureState(false);
        refs.setTip(name, tip);
        recordIfChanged(before);
        return tip;
    }

    /** Deletes a branch name. The versions stay; only the name goes away. */
    public void deleteBranch(String name) {
        if (!refs.hasBranch(name)) throw new VcsException("Unknown branch: " + name);
        if (name.equals(refs.currentBranch())) throw new VcsException("Cannot delete the branch you are on.");

        UndoHistory.State before = captureState(false);
        refs.removeBranch(name);
        recordIfChanged(before);
    }

    /**
     * Merges {@code branch} into the current branch.
     *
     * <ul>
     *   <li>Already contained in the current branch: nothing to do.</li>
     *   <li>The current branch is an ancestor of it: the current branch moves forward (fast-forward).</li>
     *   <li>Otherwise: a three-way merge against the closest common ancestor, recorded as a new
     *       version with both parents. The merged tree is computed completely before anything
     *       changes, so a merge that fails or is aborted leaves the repository as it was.</li>
     * </ul>
     */
    public MergeResult merge(String branch, String author, ConflictResolver resolver) {
        if (refs.isDetached()) throw new VcsException("HEAD is detached: check out a branch before merging.");
        if (!refs.hasBranch(branch)) throw new VcsException("Unknown branch: " + branch);
        if (branch.equals(refs.currentBranch())) throw new VcsException("Cannot merge a branch into itself.");
        StatusReport status = status();
        requireNoUnrecordedChanges(status);

        String oursId = refs.headCommitId();
        String theirsId = refs.tipOf(branch);
        if (oursId != null && Ancestry.isAncestor(store, theirsId, oursId)) return MergeResult.alreadyUpToDate(oursId);

        UndoHistory.State before = captureState(true);
        if (oursId == null || Ancestry.isAncestor(store, oursId, theirsId)) {
            switchWorkingArea(headTree(), treeOf(theirsId), status);
            refs.advanceCurrentBranch(theirsId);
            recordIfChanged(before);
            return MergeResult.fastForward(theirsId);
        }

        Commit ours = store.requireCommit(oursId);
        Commit theirs = store.requireCommit(theirsId);
        String baseId = Ancestry.closestCommonAncestor(store, oursId, theirsId);
        Commit base = baseId == null ? null : store.requireCommit(baseId);
        Merger.Plan plan = Merger.plan(store, base, ours, theirs, branch, resolver);
        requireNoFolderClash(plan.tree);
        requireNoOverwrite(plan.tree, status);

        // Everything is decided: from here on the repository changes.
        for (String blobId : plan.newBlobs.keys()) store.putBlob(blobId, plan.newBlobs.get(blobId));
        String message = "Merge branch '" + branch + "' into " + refs.currentBranch();
        int generation = Math.max(ours.generation(), theirs.generation()) + 1;
        Commit merge = Commit.create(new String[] { oursId, theirsId }, generation, author, message,
                System.currentTimeMillis(), plan.tree);
        store.putCommit(merge);
        switchWorkingArea(ours.tree(), plan.tree, status);
        refs.advanceCurrentBranch(merge.id());
        recordIfChanged(before);
        return MergeResult.merged(merge.id(), plan.conflictsResolved);
    }

    /** Undoes the last operation. Returns false when there is nothing to undo. */
    public boolean undo() {
        if (!history.canUndo()) return false;
        UndoHistory.State target = history.nextUndo();
        UndoHistory.State current = captureState(target.rewritesWorkingArea);
        restore(target);
        history.undone(current);
        return true;
    }

    /** Redoes the last undone operation. Returns false when there is nothing to redo. */
    public boolean redo() {
        if (!history.canRedo()) return false;
        UndoHistory.State target = history.nextRedo();
        UndoHistory.State current = captureState(target.rewritesWorkingArea);
        restore(target);
        history.redone(current);
        return true;
    }

    // ------------------------------------------------------------------- for RepositoryStore

    Workspace workspace() {
        return workspace;
    }

    ObjectStore store() {
        return store;
    }

    Refs refs() {
        return refs;
    }

    StagingArea index() {
        return index;
    }

    UndoHistory undoHistory() {
        return history;
    }

    // -------------------------------------------------------------------------------- helpers

    /** The version a branch name, a full id or a unique prefix stands for. */
    private String resolveVersion(String idOrPrefix) {
        if (refs.hasBranch(idOrPrefix)) return refs.tipOf(idOrPrefix);
        String id = store.resolveCommit(idOrPrefix);
        if (id == null) throw new VcsException("Unknown version: " + idOrPrefix);
        return id;
    }

    private HashTable<String> treeOf(String commitId) {
        return commitId == null ? new HashTable<String>() : store.requireCommit(commitId).tree();
    }

    private HashTable<String> headTree() {
        return treeOf(refs.headCommitId());
    }

    private UndoHistory.State captureState(boolean rewritesWorkingArea) {
        return new UndoHistory.State(refs.copy(), index.copy(), rewritesWorkingArea);
    }

    private void recordIfChanged(UndoHistory.State before) {
        if (!refs.sameAs(before.refs) || !index.sameAs(before.index)) history.record(before);
    }

    private void restore(UndoHistory.State state) {
        if (state.rewritesWorkingArea) {
            StatusReport status = status();
            if (status.hasUnmarkedEdits())
                throw new VcsException("Your files have changes that would be overwritten. Record or discard them first.");
            switchWorkingArea(headTree(), treeOf(state.refs.headCommitId()), status);
        }
        refs = state.refs.copy();
        index = state.index.copy();
    }

    private static void requireNoUnrecordedChanges(StatusReport status) {
        if (status.hasUnrecordedChanges())
            throw new VcsException("You have unrecorded changes. Record or discard them first.");
    }

    /**
     * An untracked file is in the way if the new tree has a file with the same name, a folder with
     * that name, or a file where the folder of the untracked file is.
     */
    private static void requireNoOverwrite(HashTable<String> newTree, StatusReport status) {
        for (String name : newTree.keys())
            for (String path = name; path != null; path = Workspace.parentOf(path))
                if (status.isUntracked(path)) throw untrackedInTheWay(path);
        for (String untracked : status.untracked())
            for (String path = Workspace.parentOf(untracked); path != null; path = Workspace.parentOf(path))
                if (newTree.containsKey(path)) throw untrackedInTheWay(untracked);
    }

    private static VcsException untrackedInTheWay(String name) {
        return new VcsException("Untracked file would be overwritten: " + name + ". Move or record it first.");
    }

    /** A version cannot have a file and a folder with the same name, because a disk cannot. */
    private static void requireNoFolderClash(HashTable<String> tree) {
        for (String name : tree.keys())
            for (String path = Workspace.parentOf(name); path != null; path = Workspace.parentOf(path))
                if (tree.containsKey(path))
                    throw new VcsException("'" + path + "' cannot be both a file and a folder. Nothing was changed.");
    }

    /** Replaces the name of a folder with the names of the files in it. */
    private String[] expandFolders(String[] names, HashTable<String> head) {
        StringSet expanded = new StringSet();
        for (String name : names) {
            boolean everything = name.equals(".");
            if (!everything) Workspace.requireTrackableName(name);
            String[] inFolder = everything ? workspace.fileNames() : workspace.fileNamesIn(name);
            boolean found = false;
            if (inFolder != null)
                for (String file : inFolder) {
                    expanded.add(file);
                    found = true;
                }
            if (inFolder != null || !workspace.exists(name))
                for (String tracked : head.keys())
                    if ((everything || tracked.equals(name) || tracked.startsWith(name + "/"))
                            && !workspace.exists(tracked)) {
                        expanded.add(tracked);
                        found = true;
                    }
            if (!found && !everything) expanded.add(name);
        }
        return expanded.sorted();
    }

    /**
     * Makes the working files match {@code to}, assuming they currently match {@code from}.
     * Only files whose content differs are written. Checks for untracked files first, so it
     * either refuses before touching anything or completes.
     */
    private void switchWorkingArea(HashTable<String> from, HashTable<String> to, StatusReport status) {
        requireNoOverwrite(to, status);
        for (String name : from.keys())
            if (!to.containsKey(name)) workspace.delete(name);
        for (String name : to.keys())
            if (!Objects.equals(from.get(name), to.get(name)) || !workspace.exists(name))
                workspace.write(name, store.blob(to.get(name)));
    }

    private Commit[] newestFirst(String[] ids) {
        Commit[] commits = new Commit[ids.length];
        for (int i = 0; i < ids.length; i++) commits[i] = store.requireCommit(ids[i]);
        Sorter.sort(commits, Repository::compareNewestFirst);
        return commits;
    }

    private static int compareNewestFirst(Commit a, Commit b) {
        if (a.generation() != b.generation()) return Integer.compare(b.generation(), a.generation());
        if (a.timestamp() != b.timestamp()) return Long.compare(b.timestamp(), a.timestamp());
        return a.id().compareTo(b.id());
    }
}

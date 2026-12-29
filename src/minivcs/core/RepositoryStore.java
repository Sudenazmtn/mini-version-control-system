package minivcs.core;

import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;
import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;

import minivcs.ds.DynArray;
import minivcs.ds.HashTable;
import minivcs.ds.Stack;

/**
 * Saves and loads the whole repository as one text file, {@code .minivcs/state.txt}.
 *
 * <p>One record per line, fields separated by tabs; backslashes, tabs and line breaks inside
 * values are escaped. Records: HEAD, REF (branch), BLOB, COMMIT, TREE (file of a commit),
 * INDEX (marked file), UNDO / UNDO_REF / UNDO_INDEX (undo and redo stacks).
 *
 * <p>Loading recomputes every blob id and commit id from the content and checks that parents,
 * files and branches point at things that exist, so a stored version altered by hand is
 * reported instead of being used. Saving writes a temporary file and then renames it, so an
 * interrupted save never leaves a half-written state.
 */
final class RepositoryStore {
    private static final String STATE_FILE = "state.txt";
    private static final String HEADER = "minivcs-state 1";
    private static final String NONE = "-";
    private static final String UNDO_STACK = "u";
    private static final String REDO_STACK = "r";

    private RepositoryStore() {
    }

    static boolean exists(Workspace workspace) {
        return stateFile(workspace).isFile();
    }

    // ------------------------------------------------------------------------------------ save

    static void save(Repository repo) {
        StringBuilder out = new StringBuilder(HEADER).append('\n');

        Refs refs = repo.refs();
        record(out, "HEAD", orNone(refs.currentBranch()), orNone(refs.detachedAt()));
        for (String branch : refs.branchNames()) record(out, "REF", branch, refs.tipOf(branch));

        ObjectStore store = repo.store();
        for (String id : store.blobIds()) record(out, "BLOB", id, escape(store.blob(id)));
        for (String id : store.commitIds()) {
            Commit c = store.commit(id);
            record(out, "COMMIT", id, String.valueOf(c.generation()), String.valueOf(c.timestamp()),
                    joinParents(c), escape(c.author()), escape(c.message()));
            for (String name : c.fileNames()) record(out, "TREE", id, escape(name), c.blobOf(name));
        }

        StagingArea index = repo.index();
        for (String name : index.fileNames()) record(out, "INDEX", escape(name), index.entryOf(name));

        writeStack(out, UNDO_STACK, repo.undoHistory().undoStack());
        writeStack(out, REDO_STACK, repo.undoHistory().redoStack());
        writeAtomically(stateFile(repo.workspace()), out.toString());
    }

    private static void writeStack(StringBuilder out, String stackName, Stack<UndoHistory.State> stack) {
        for (int i = 0; i < stack.size(); i++) {
            UndoHistory.State state = stack.get(i);
            String position = String.valueOf(i);
            record(out, "UNDO", stackName, state.rewritesWorkingArea ? "1" : "0",
                    orNone(state.refs.currentBranch()), orNone(state.refs.detachedAt()));
            for (String branch : state.refs.branchNames())
                record(out, "UNDO_REF", stackName, position, branch, state.refs.tipOf(branch));
            for (String name : state.index.fileNames())
                record(out, "UNDO_INDEX", stackName, position, escape(name), state.index.entryOf(name));
        }
    }

    private static void record(StringBuilder out, String... fields) {
        for (int i = 0; i < fields.length; i++) out.append(i == 0 ? "" : "\t").append(fields[i]);
        out.append('\n');
    }

    private static void writeAtomically(File target, String content) {
        try {
            File directory = target.getParentFile();
            if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException("cannot create " + directory);
            Path temporary = new File(directory, STATE_FILE + ".tmp").toPath();
            Files.write(temporary, content.getBytes(StandardCharsets.UTF_8));
            try {
                Files.move(temporary, target.toPath(), REPLACE_EXISTING, ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporary, target.toPath(), REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("cannot save the repository", e);
        }
    }

    // ------------------------------------------------------------------------------------ load

    /** Rows of one undo or redo entry, collected while reading. */
    private static final class StateRows {
        final boolean rewritesWorkingArea;
        final String currentBranch;
        final String detachedAt;
        final HashTable<String> tips = new HashTable<>();
        final StagingArea index = new StagingArea();

        StateRows(boolean rewritesWorkingArea, String currentBranch, String detachedAt) {
            this.rewritesWorkingArea = rewritesWorkingArea;
            this.currentBranch = currentBranch;
            this.detachedAt = detachedAt;
        }
    }

    static Repository load(Workspace workspace) {
        return load(workspace, stateFile(workspace));
    }

    /** Loads the state from {@code source}, for a repository that will live in {@code workspace}. */
    static Repository load(Workspace workspace, File source) {
        String[] lines = read(source).split("\n", -1);
        if (!lines[0].equals(HEADER)) throw damaged("unknown file format");

        ObjectStore store = new ObjectStore();
        HashTable<String> tips = new HashTable<>();
        String currentBranch = Refs.DEFAULT_BRANCH;
        String detachedAt = null;
        StagingArea index = new StagingArea();
        DynArray<String[]> commitRecords = new DynArray<>();
        HashTable<HashTable<String>> trees = new HashTable<>();
        DynArray<StateRows> undoRows = new DynArray<>();
        DynArray<StateRows> redoRows = new DynArray<>();

        int lineNumber = 1;
        try {
            for (; lineNumber < lines.length; lineNumber++) {
                if (lines[lineNumber].isEmpty()) continue;
                String[] f = lines[lineNumber].split("\t", -1);
                switch (f[0]) {
                    case "HEAD":
                        currentBranch = noneToNull(f[1]);
                        detachedAt = noneToNull(f[2]);
                        break;
                    case "REF":
                        tips.put(f[1], f[2]);
                        break;
                    case "BLOB": {
                        String content = unescape(f[2]);
                        if (!ObjectStore.blobIdOf(content).equals(f[1]))
                            throw damaged("the content of file " + Commit.shortId(f[1]) + " was altered");
                        store.putBlob(f[1], content);
                        break;
                    }
                    case "COMMIT":
                        commitRecords.add(f);
                        break;
                    case "TREE":
                        Workspace.requireTrackableName(unescape(f[2]));
                        treeFor(trees, f[1]).put(unescape(f[2]), f[3]);
                        break;
                    case "INDEX":
                        index.stage(unescape(f[1]), f[2]);
                        break;
                    case "UNDO":
                        stackRows(f[1], undoRows, redoRows)
                                .add(new StateRows(f[2].equals("1"), noneToNull(f[3]), noneToNull(f[4])));
                        break;
                    case "UNDO_REF":
                        stackRows(f[1], undoRows, redoRows).get(Integer.parseInt(f[2])).tips.put(f[3], f[4]);
                        break;
                    case "UNDO_INDEX":
                        stackRows(f[1], undoRows, redoRows).get(Integer.parseInt(f[2])).index.stage(unescape(f[3]), f[4]);
                        break;
                    default:
                        throw damaged("unknown record '" + f[0] + "' on line " + (lineNumber + 1));
                }
            }
            for (String[] f : commitRecords) {
                HashTable<String> tree = trees.containsKey(f[1]) ? trees.get(f[1]) : new HashTable<String>();
                String[] parents = f[4].isEmpty() ? new String[0] : f[4].split(",");
                Commit commit = new Commit(f[1], parents, unescape(f[5]), unescape(f[6]),
                        Long.parseLong(f[3]), Integer.parseInt(f[2]), tree);
                if (!commit.hasValidId()) throw damaged("version " + commit.shortId() + " was altered after it was recorded");
                store.putCommit(commit);
            }
        } catch (IndexOutOfBoundsException | NumberFormatException e) {
            throw damaged("malformed record near line " + (lineNumber + 1));
        }

        verifyReferences(store, tips, detachedAt);
        UndoHistory history = new UndoHistory();
        for (StateRows rows : undoRows) history.undoStack().push(toState(rows));
        for (StateRows rows : redoRows) history.redoStack().push(toState(rows));
        return new Repository(workspace, store, new Refs(tips, currentBranch, detachedAt), index, history);
    }

    /** Every parent, file and branch must point at something that exists; generations must add up. */
    private static void verifyReferences(ObjectStore store, HashTable<String> tips, String detachedAt) {
        for (String id : store.commitIds()) {
            Commit commit = store.commit(id);
            int expectedGeneration = 0;
            for (int i = 0; i < commit.parentCount(); i++) {
                Commit parent = store.commit(commit.parent(i));
                if (parent == null) throw damaged("version " + commit.shortId() + " has a missing parent");
                expectedGeneration = Math.max(expectedGeneration, parent.generation() + 1);
            }
            if (commit.generation() != expectedGeneration)
                throw damaged("version " + commit.shortId() + " has a wrong generation number");
            for (String name : commit.fileNames())
                if (!store.hasBlob(commit.blobOf(name)))
                    throw damaged("version " + commit.shortId() + " refers to missing content of " + name);
        }
        for (String branch : tips.keys())
            if (store.commit(tips.get(branch)) == null) throw damaged("branch '" + branch + "' points at a missing version");
        if (detachedAt != null && store.commit(detachedAt) == null) throw damaged("HEAD points at a missing version");
    }

    private static UndoHistory.State toState(StateRows rows) {
        return new UndoHistory.State(new Refs(rows.tips, rows.currentBranch, rows.detachedAt), rows.index,
                rows.rewritesWorkingArea);
    }

    private static DynArray<StateRows> stackRows(String name, DynArray<StateRows> undo, DynArray<StateRows> redo) {
        if (name.equals(UNDO_STACK)) return undo;
        if (name.equals(REDO_STACK)) return redo;
        throw damaged("unknown undo stack '" + name + "'");
    }

    private static HashTable<String> treeFor(HashTable<HashTable<String>> trees, String commitId) {
        HashTable<String> tree = trees.get(commitId);
        if (tree == null) {
            tree = new HashTable<>();
            trees.put(commitId, tree);
        }
        return tree;
    }

    // --------------------------------------------------------------------------------- helpers

    private static File stateFile(Workspace workspace) {
        return new File(workspace.metadataDirectory(), STATE_FILE);
    }

    private static String read(File file) {
        try {
            return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("cannot read the repository", e);
        }
    }

    private static VcsException damaged(String detail) {
        return new VcsException("The repository is damaged: " + detail + ".");
    }

    private static String joinParents(Commit commit) {
        StringBuilder joined = new StringBuilder();
        for (int i = 0; i < commit.parentCount(); i++) joined.append(i == 0 ? "" : ",").append(commit.parent(i));
        return joined.toString();
    }

    private static String orNone(String value) {
        return value == null ? NONE : value;
    }

    private static String noneToNull(String value) {
        return value.equals(NONE) ? null : value;
    }

    private static String escape(String text) {
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '\\': out.append("\\\\"); break;
                case '\t': out.append("\\t"); break;
                case '\n': out.append("\\n"); break;
                case '\r': out.append("\\r"); break;
                default: out.append(c);
            }
        }
        return out.toString();
    }

    private static String unescape(String text) {
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c != '\\' || i + 1 == text.length()) {
                out.append(c);
                continue;
            }
            char next = text.charAt(++i);
            switch (next) {
                case 't': out.append('\t'); break;
                case 'n': out.append('\n'); break;
                case 'r': out.append('\r'); break;
                default: out.append(next);
            }
        }
        return out.toString();
    }
}

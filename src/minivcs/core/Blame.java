package minivcs.core;

import minivcs.diff.LineDiff;
import minivcs.diff.TextLines;
import minivcs.ds.HashTable;

/**
 * Finds the version that introduced each line of a file.
 *
 * <p>All lines start at the given version. A version passes every line that its parent already had
 * to that parent (a line diff tells which ones); the lines that no parent had were introduced
 * there. Versions are visited from the highest generation down, so a version is visited only after
 * all its descendants, and only once.
 *
 * <p>Costs one line diff per parent link where the file changed, plus O(L) per visited version for
 * L lines. It stops as soon as every line has an owner.
 */
final class Blame {
    private static final int NOT_HERE = -1;

    private final ObjectStore store;
    private final String fileName;
    private final BlameLine[] result;
    private int linesLeft;
    /** Version id to, for each line of the result, its position in that version (or NOT_HERE). */
    private final HashTable<int[]> pending = new HashTable<>();

    private Blame(ObjectStore store, String fileName, int lineCount) {
        this.store = store;
        this.fileName = fileName;
        this.result = new BlameLine[lineCount];
        this.linesLeft = lineCount;
    }

    static BlameLine[] blame(ObjectStore store, Commit start, String fileName) {
        int lineCount = linesOf(store, start.blobOf(fileName)).length;
        Blame blame = new Blame(store, fileName, lineCount);
        int[] all = new int[lineCount];
        for (int i = 0; i < lineCount; i++) all[i] = i;
        blame.pending.put(start.id(), all);
        while (blame.linesLeft > 0) blame.visit(blame.takeNewest());
        return blame.result;
    }

    private Commit takeNewest() {
        Commit newest = null;
        for (String id : pending.keys()) {
            Commit commit = store.requireCommit(id);
            if (newest == null || commit.generation() > newest.generation()) newest = commit;
        }
        return newest;
    }

    private void visit(Commit commit) {
        int[] positions = pending.remove(commit.id());
        String blob = commit.blobOf(fileName);
        String[] lines = null;
        for (int p = 0; p < commit.parentCount(); p++) {
            Commit parent = store.requireCommit(commit.parent(p));
            String parentBlob = parent.blobOf(fileName);
            if (parentBlob == null) continue;
            if (parentBlob.equals(blob)) {
                pass(positions, parent, null);
                return;
            }
        }
        for (int p = 0; p < commit.parentCount(); p++) {
            Commit parent = store.requireCommit(commit.parent(p));
            if (parent.blobOf(fileName) == null) continue;
            if (lines == null) lines = linesOf(store, blob);
            pass(positions, parent, LineDiff.match(lines, linesOf(store, parent.blobOf(fileName))));
        }
        if (lines == null) lines = linesOf(store, blob);
        for (int i = 0; i < positions.length; i++) {
            if (positions[i] == NOT_HERE) continue;
            result[i] = new BlameLine(commit, lines[positions[i]]);
            linesLeft--;
        }
    }

    /** Moves the lines that the parent has to the parent. A null match means all of them. */
    private void pass(int[] positions, Commit parent, int[] match) {
        int[] target = pending.get(parent.id());
        for (int i = 0; i < positions.length; i++) {
            if (positions[i] == NOT_HERE) continue;
            int inParent = match == null ? positions[i] : match[positions[i]];
            if (inParent < 0) continue;
            if (target == null) {
                target = new int[positions.length];
                for (int j = 0; j < target.length; j++) target[j] = NOT_HERE;
                pending.put(parent.id(), target);
            }
            target[i] = inParent;
            positions[i] = NOT_HERE;
        }
    }

    private static String[] linesOf(ObjectStore store, String blobId) {
        return TextLines.split(store.blob(blobId));
    }
}

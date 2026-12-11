package minivcs.core;

import java.util.Objects;

import minivcs.diff.Merge3;
import minivcs.ds.HashTable;
import minivcs.ds.StringSet;

/**
 * Computes the file tree of a three-way merge without changing anything.
 *
 * <p>Each file is compared in three versions: base (the closest common ancestor), ours and
 * theirs. If only one side changed it, that side wins; if both made the same change, it is kept.
 * If both changed it differently, a line-level merge ({@link Merge3}) is tried, and if the two
 * sides touched the same lines the {@link ConflictResolver} decides. Since nothing is written
 * here, an aborted merge leaves the repository exactly as it was.
 *
 * <p>O(F) comparisons of blob ids for F files, plus the cost of the line-level merges.
 */
final class Merger {

    /** The outcome: the merged tree and the new file contents it refers to. */
    static final class Plan {
        final HashTable<String> tree;
        final HashTable<String> newBlobs;
        final int conflictsResolved;

        Plan(HashTable<String> tree, HashTable<String> newBlobs, int conflictsResolved) {
            this.tree = tree;
            this.newBlobs = newBlobs;
            this.conflictsResolved = conflictsResolved;
        }
    }

    private Merger() {
    }

    /**
     * @param base null when the two histories have no common ancestor
     * @throws VcsException when the user aborts a conflict
     */
    static Plan plan(ObjectStore store, Commit base, Commit ours, Commit theirs, String theirBranch,
                     ConflictResolver resolver) {
        HashTable<String> baseTree = base == null ? new HashTable<String>() : base.tree();
        StringSet names = new StringSet();
        for (String name : baseTree.keys()) names.add(name);
        for (String name : ours.tree().keys()) names.add(name);
        for (String name : theirs.tree().keys()) names.add(name);

        HashTable<String> merged = new HashTable<>();
        HashTable<String> newBlobs = new HashTable<>();
        int conflictsResolved = 0;
        for (String name : names.sorted()) {
            String baseBlob = baseTree.get(name);
            String ourBlob = ours.blobOf(name);
            String theirBlob = theirs.blobOf(name);

            String result;
            if (Objects.equals(ourBlob, theirBlob)) result = ourBlob;
            else if (Objects.equals(ourBlob, baseBlob)) result = theirBlob;
            else if (Objects.equals(theirBlob, baseBlob)) result = ourBlob;
            else {
                result = mergeLines(store, baseBlob, ourBlob, theirBlob, newBlobs);
                if (result == null) {
                    conflictsResolved++;
                    result = askUser(store, resolver, name, ourBlob, theirBlob, theirBranch);
                }
            }
            if (result != null) merged.put(name, result);
        }
        return new Plan(merged, newBlobs, conflictsResolved);
    }

    /** Line-level merge of a file both sides edited; null when it cannot be done automatically. */
    private static String mergeLines(ObjectStore store, String baseBlob, String ourBlob, String theirBlob,
                                     HashTable<String> newBlobs) {
        if (baseBlob == null || ourBlob == null || theirBlob == null) return null;
        String text = Merge3.merge(store.blob(baseBlob), store.blob(ourBlob), store.blob(theirBlob));
        if (text == null) return null;
        String id = ObjectStore.blobIdOf(text);
        newBlobs.put(id, text);
        return id;
    }

    private static String askUser(ObjectStore store, ConflictResolver resolver, String name, String ourBlob,
                                  String theirBlob, String theirBranch) {
        String ours = ourBlob == null ? null : store.blob(ourBlob);
        String theirs = theirBlob == null ? null : store.blob(theirBlob);
        switch (resolver.choose(name, ours, theirs, theirBranch)) {
            case OURS:
                return ourBlob;
            case THEIRS:
                return theirBlob;
            default:
                throw new VcsException("Merge aborted. Nothing was changed.");
        }
    }
}

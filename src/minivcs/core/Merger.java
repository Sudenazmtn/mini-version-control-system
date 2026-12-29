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
 * If both changed it differently, the file is merged line by line ({@link Merge3}), and the
 * {@link ConflictResolver} decides only the parts that both sides changed. If one side deleted the
 * file or both created it, there is nothing to merge line by line and the resolver chooses one
 * whole version. Since nothing is written here, an aborted merge leaves the repository exactly as
 * it was.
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

    private final ObjectStore store;
    private final ConflictResolver resolver;
    private final String theirBranch;
    private final HashTable<String> newBlobs = new HashTable<>();
    private int conflictsResolved;

    private Merger(ObjectStore store, ConflictResolver resolver, String theirBranch) {
        this.store = store;
        this.resolver = resolver;
        this.theirBranch = theirBranch;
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
        Merger merger = new Merger(store, resolver, theirBranch);
        for (String name : names.sorted()) {
            String baseBlob = baseTree.get(name);
            String ourBlob = ours.blobOf(name);
            String theirBlob = theirs.blobOf(name);

            String result;
            if (Objects.equals(ourBlob, theirBlob)) result = ourBlob;
            else if (Objects.equals(ourBlob, baseBlob)) result = theirBlob;
            else if (Objects.equals(theirBlob, baseBlob)) result = ourBlob;
            else {
                result = merger.combine(name, baseBlob, ourBlob, theirBlob);
            }
            if (result != null) merged.put(name, result);
        }
        return new Plan(merged, merger.newBlobs, merger.conflictsResolved);
    }

    /** The blob id (null = deleted) of a file that both sides changed in different ways. */
    private String combine(String name, String baseBlob, String ourBlob, String theirBlob) {
        if (baseBlob == null || ourBlob == null || theirBlob == null) {
            String ours = ourBlob == null ? null : store.blob(ourBlob);
            String theirs = theirBlob == null ? null : store.blob(theirBlob);
            return keepOurs(name, ours, theirs) ? ourBlob : theirBlob;
        }
        String text = Merge3.merge(store.blob(baseBlob), store.blob(ourBlob), store.blob(theirBlob),
                (ours, theirs) -> keepOurs(name, ours, theirs) ? ours : theirs);
        String id = ObjectStore.blobIdOf(text);
        newBlobs.put(id, text);
        return id;
    }

    private boolean keepOurs(String name, String ours, String theirs) {
        ConflictResolver.Choice choice = resolver.choose(name, ours, theirs, theirBranch);
        if (choice == ConflictResolver.Choice.ABORT) throw new VcsException("Merge aborted. Nothing was changed.");
        conflictsResolved++;
        return choice == ConflictResolver.Choice.OURS;
    }
}

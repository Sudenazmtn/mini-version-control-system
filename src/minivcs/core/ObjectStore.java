package minivcs.core;

import minivcs.ds.HashTable;
import minivcs.util.Sha1;

/**
 * Content-addressed storage for file contents (blobs) and commits, each keyed by its SHA-1.
 *
 * <p>Because the key is the hash of the content, storing a file that did not change is free:
 * it maps to a blob that is already there. Lookups by full id are O(1) on average.
 */
final class ObjectStore {
    private static final int MIN_PREFIX_LENGTH = 4;

    private final HashTable<String> blobs = new HashTable<>();
    private final HashTable<Commit> commits = new HashTable<>();

    static String blobIdOf(String content) {
        return Sha1.hash(content);
    }

    /** Stores a blob under its id; the caller computed the id with {@link #blobIdOf}. */
    void putBlob(String id, String content) {
        blobs.put(id, content);
    }

    String blob(String id) {
        return blobs.get(id);
    }

    boolean hasBlob(String id) {
        return blobs.containsKey(id);
    }

    String[] blobIds() {
        return blobs.keys();
    }

    void putCommit(Commit commit) {
        commits.put(commit.id(), commit);
    }

    Commit commit(String id) {
        return commits.get(id);
    }

    Commit requireCommit(String id) {
        Commit commit = commits.get(id);
        if (commit == null) throw new VcsException("Unknown version: " + id);
        return commit;
    }

    String[] commitIds() {
        return commits.keys();
    }

    /**
     * The full id for a full id or for a unique prefix of at least 4 characters; null when
     * nothing matches. O(1) for a full id, O(V) for a prefix (every commit is checked).
     *
     * @throws VcsException when the prefix matches more than one version
     */
    String resolveCommit(String idOrPrefix) {
        if (commits.containsKey(idOrPrefix)) return idOrPrefix;
        if (idOrPrefix.length() < MIN_PREFIX_LENGTH) return null;
        String match = null;
        for (String id : commits.keys()) {
            if (!id.startsWith(idOrPrefix)) continue;
            if (match != null) throw new VcsException("'" + idOrPrefix + "' matches more than one version; type more characters.");
            match = id;
        }
        return match;
    }
}

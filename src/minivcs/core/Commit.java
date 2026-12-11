package minivcs.core;

import minivcs.ds.HashTable;
import minivcs.util.Sha1;

/**
 * An immutable recorded version.
 *
 * <p>The id is the SHA-1 of everything else in the commit: its file tree, parents, author, time
 * and message. Changing any of them changes the id, which is how a version altered after it was
 * recorded is detected when the repository is loaded.
 *
 * <p>The tree maps each file name to the id of its content blob. A file that did not change
 * between two versions points at the same blob, so its text is stored only once.
 *
 * <p>The generation is the length of the longest path back to the first version (first version
 * = 0, otherwise 1 + the largest parent generation). A commit can only be an ancestor of commits
 * with a higher generation, which lets ancestor searches stop early.
 */
public final class Commit {
    /** Number of id characters shown to users; any unique prefix of at least 4 is accepted back. */
    public static final int SHORT_ID_LENGTH = 8;

    private final String id;
    private final String[] parents;
    private final String author;
    private final String message;
    private final long timestamp;
    private final int generation;
    private final HashTable<String> tree;

    Commit(String id, String[] parents, String author, String message, long timestamp, int generation,
           HashTable<String> tree) {
        this.id = id;
        this.parents = parents;
        this.author = author;
        this.message = message;
        this.timestamp = timestamp;
        this.generation = generation;
        this.tree = tree;
    }

    /** Builds a new commit and computes its id. The tree must not be modified afterwards. */
    static Commit create(String[] parents, int generation, String author, String message, long timestamp,
                         HashTable<String> tree) {
        String id = computeId(parents, author, message, timestamp, tree);
        return new Commit(id, parents.clone(), author, message, timestamp, generation, tree);
    }

    public static String shortId(String id) {
        return id.length() <= SHORT_ID_LENGTH ? id : id.substring(0, SHORT_ID_LENGTH);
    }

    public String id() {
        return id;
    }

    public String shortId() {
        return shortId(id);
    }

    public String author() {
        return author;
    }

    public String message() {
        return message;
    }

    /** Milliseconds since the epoch. */
    public long timestamp() {
        return timestamp;
    }

    public int generation() {
        return generation;
    }

    /** Number of versions this one was created from: 0 for the first version, 2 for a merge. */
    public int parentCount() {
        return parents.length;
    }

    public String parent(int index) {
        return parents[index];
    }

    public boolean isMerge() {
        return parents.length > 1;
    }

    /** Names of the files in this version, alphabetically. */
    public String[] fileNames() {
        return tree.sortedKeys();
    }

    /** Blob id of the file in this version, or null if the version does not contain it. */
    public String blobOf(String fileName) {
        return tree.get(fileName);
    }

    /** The file tree itself, for the core. Never modify it: commits are immutable. */
    HashTable<String> tree() {
        return tree;
    }

    /** True when the stored id still matches the content, i.e. nothing was altered. */
    boolean hasValidId() {
        return id.equals(computeId(parents, author, message, timestamp, tree));
    }

    private static String computeId(String[] parents, String author, String message, long timestamp,
                                    HashTable<String> tree) {
        StringBuilder content = new StringBuilder("tree\n");
        for (String name : tree.sortedKeys()) content.append(name).append(' ').append(tree.get(name)).append('\n');
        for (String parent : parents) content.append("parent ").append(parent).append('\n');
        content.append("author ").append(author).append('\n');
        content.append("time ").append(timestamp).append('\n');
        content.append('\n').append(message);
        return Sha1.hash(content.toString());
    }
}

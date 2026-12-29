package minivcs.core;

/** Which versions of a history to keep. A condition that was not set accepts every version. */
public final class HistoryFilter {
    private String author;
    private String fileName;
    private long from = Long.MIN_VALUE;
    private long before = Long.MAX_VALUE;

    /** Only versions by this author; upper and lower case are the same. */
    public HistoryFilter byAuthor(String author) {
        this.author = author;
        return this;
    }

    /** Only versions that added, changed or removed this file. */
    public HistoryFilter touching(String fileName) {
        this.fileName = fileName;
        return this;
    }

    /** Only versions recorded at or after this time (milliseconds since the epoch). */
    public HistoryFilter from(long time) {
        this.from = time;
        return this;
    }

    /** Only versions recorded before this time (milliseconds since the epoch). */
    public HistoryFilter before(long time) {
        this.before = time;
        return this;
    }

    /** @param firstParent the version this one was created from, or null for the first version */
    boolean accepts(Commit commit, Commit firstParent) {
        if (author != null && !author.equalsIgnoreCase(commit.author())) return false;
        if (commit.timestamp() < from || commit.timestamp() >= before) return false;
        if (fileName == null) return true;
        String now = commit.blobOf(fileName);
        String earlier = firstParent == null ? null : firstParent.blobOf(fileName);
        return now == null ? earlier != null : !now.equals(earlier);
    }
}

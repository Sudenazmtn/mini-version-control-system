package minivcs.core;

/** One line of a file together with the version that introduced it. */
public final class BlameLine {
    private final Commit commit;
    private final String text;

    BlameLine(Commit commit, String text) {
        this.commit = commit;
        this.text = text;
    }

    public Commit commit() {
        return commit;
    }

    /** The line, including its line break if it has one. */
    public String text() {
        return text;
    }
}

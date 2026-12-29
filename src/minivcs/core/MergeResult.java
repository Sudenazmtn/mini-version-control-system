package minivcs.core;

/** What a merge did. */
public final class MergeResult {

    public enum Kind {
        /** The other branch was already part of the current one; nothing changed. */
        ALREADY_UP_TO_DATE,
        /** The current branch was an ancestor of the other one and simply moved forward. */
        FAST_FORWARD,
        /** A new version with two parents was recorded. */
        MERGED
    }

    private final Kind kind;
    private final String commitId;
    private final int conflictsResolved;

    private MergeResult(Kind kind, String commitId, int conflictsResolved) {
        this.kind = kind;
        this.commitId = commitId;
        this.conflictsResolved = conflictsResolved;
    }

    static MergeResult alreadyUpToDate(String headId) {
        return new MergeResult(Kind.ALREADY_UP_TO_DATE, headId, 0);
    }

    static MergeResult fastForward(String newHeadId) {
        return new MergeResult(Kind.FAST_FORWARD, newHeadId, 0);
    }

    static MergeResult merged(String mergeCommitId, int conflictsResolved) {
        return new MergeResult(Kind.MERGED, mergeCommitId, conflictsResolved);
    }

    public Kind kind() {
        return kind;
    }

    /** The version HEAD points at after the merge. */
    public String commitId() {
        return commitId;
    }

    /** Number of conflicts the user had to decide. One file can have several. */
    public int conflictsResolved() {
        return conflictsResolved;
    }
}

package minivcs.core;

/**
 * Decides a merge conflict: both branches changed the same file in different ways and the
 * changes could not be combined line by line. The core asks; the user interface answers.
 */
public interface ConflictResolver {

    enum Choice { OURS, THEIRS, ABORT }

    /**
     * @param fileName    the file in conflict
     * @param ours        its content on the current branch, or null if that branch deleted it
     * @param theirs      its content on the branch being merged, or null if that branch deleted it
     * @param theirBranch name of the branch being merged
     * @return which content to keep; {@link Choice#ABORT} cancels the merge without changing anything
     */
    Choice choose(String fileName, String ours, String theirs, String theirBranch);
}

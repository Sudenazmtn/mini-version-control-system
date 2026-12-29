package minivcs.core;

/**
 * Decides a merge conflict: both branches changed the same part of a file in different ways, or
 * one changed a file that the other deleted. The core asks; the user interface answers.
 */
public interface ConflictResolver {

    enum Choice { OURS, THEIRS, ABORT }

    /**
     * @param fileName    the file in conflict
     * @param ours        the part in conflict on the current branch (the whole file if it cannot be
     *                    merged by lines), or null if that branch deleted the file
     * @param theirs      the same part on the branch being merged, or null if that branch deleted the file
     * @param theirBranch name of the branch being merged
     * @return which content to keep; {@link Choice#ABORT} cancels the merge without changing anything
     */
    Choice choose(String fileName, String ours, String theirs, String theirBranch);
}

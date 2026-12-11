package minivcs.diff;

/**
 * Line-level three-way merge of one file.
 *
 * <p>Owner: Melike (Kişi B). Called by the merge when both branches changed the same file in
 * different ways.
 */
public final class Merge3 {
    private Merge3() {
    }

    /**
     * @param base   the file in the closest common ancestor
     * @param ours   the file on the current branch
     * @param theirs the file on the branch being merged
     * @return the merged text, or null if both sides changed the same lines (a conflict the user
     *         must resolve)
     */
    public static String merge(String base, String ours, String theirs) {
        // TODO (Melike): diff base->ours and base->theirs, combine the non-overlapping changes.
        return null;
    }
}

package minivcs.diff;

/**
 * Line-level three-way merge of one file.
 *
 * <p>The base text is compared with both sides. Base lines that are unchanged on both sides cut
 * the file into parts. A part that only one side changed is taken from that side. A part that both
 * sides changed differently is a conflict, and the caller decides that part only, so the other
 * changes of both sides are kept.
 *
 * <p>Costs two line diffs plus O(N) for N lines.
 */
public final class Merge3 {

    /** Decides a part that both sides changed in different ways. */
    public interface ConflictChooser {
        /** Returns the text to keep. A side that removed the lines is an empty text. */
        String choose(String ours, String theirs);
    }

    private Merge3() {
    }

    /**
     * @param base    the file in the closest common ancestor
     * @param ours    the file on the current branch
     * @param theirs  the file on the branch being merged
     * @param chooser asked once for every conflict, from top to bottom
     * @return the merged text
     */
    public static String merge(String base, String ours, String theirs, ConflictChooser chooser) {
        String[] b = TextLines.split(base);
        String[] o = TextLines.split(ours);
        String[] t = TextLines.split(theirs);
        int[] toOurs = LineDiff.match(b, o);
        int[] toTheirs = LineDiff.match(b, t);

        StringBuilder merged = new StringBuilder();
        int bPos = 0;
        int oPos = 0;
        int tPos = 0;
        for (int i = 0; i <= b.length; i++) {
            boolean end = i == b.length;
            if (!end && (toOurs[i] < 0 || toTheirs[i] < 0)) continue;   // changed on some side
            int oEnd = end ? o.length : toOurs[i];
            int tEnd = end ? t.length : toTheirs[i];
            merged.append(mergePart(join(b, bPos, i), join(o, oPos, oEnd), join(t, tPos, tEnd), chooser));
            if (!end) merged.append(b[i]);
            bPos = i + 1;
            oPos = oEnd + 1;
            tPos = tEnd + 1;
        }
        return merged.toString();
    }

    private static String mergePart(String base, String ours, String theirs, ConflictChooser chooser) {
        if (ours.equals(theirs)) return ours;
        if (ours.equals(base)) return theirs;
        if (theirs.equals(base)) return ours;
        return chooser.choose(ours, theirs);
    }

    private static String join(String[] lines, int from, int to) {
        if (from >= to) return "";
        StringBuilder text = new StringBuilder();
        for (int i = from; i < to; i++) text.append(lines[i]);
        return text.toString();
    }
}

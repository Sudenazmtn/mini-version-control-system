package minivcs.diff;

import minivcs.ds.DynArray;
import minivcs.ds.HashTable;

/**
 * The smallest line-by-line difference between two texts (Myers' algorithm).
 *
 * <p>The problem is a walk on a grid: start at (0, 0), end at (N, M). A step right removes a line
 * of the old text, a step down adds a line of the new text, and a diagonal step keeps a line that
 * is equal in both. Diagonal steps are free, so the path with the fewest right and down steps is
 * the smallest diff. D is that number of steps.
 *
 * <p>The search starts from both corners at the same time. Where the two searches meet, the
 * problem is cut into two smaller ones, which are solved the same way (divide and conquer).
 *
 * <p>Time O((N + M) D) in the worst case, about O(N + M + D^2) on average; space O(N + M).
 * Similar files have a small D, so comparing them is almost linear. The classic LCS table always
 * needs O(N M) time and space.
 */
public final class LineDiff {
    private static final int NOT_MATCHED = -1;

    /** The lines that take part in the search, as numbers (equal lines have equal numbers). */
    private final int[] oldTokens;
    private final int[] newTokens;
    /** match[i] = the new line that old line i is paired with, or NOT_MATCHED. */
    private final int[] match;
    /** Furthest x reached on each diagonal, for the forward and the backward search. */
    private final int[] forward;
    private final int[] backward;

    private LineDiff(int[] oldTokens, int[] newTokens) {
        this.oldTokens = oldTokens;
        this.newTokens = newTokens;
        this.match = new int[oldTokens.length];
        for (int i = 0; i < match.length; i++) match[i] = NOT_MATCHED;
        int diagonals = 2 * (oldTokens.length + newTokens.length) + 3;
        this.forward = new int[diagonals];
        this.backward = new int[diagonals];
    }

    /** Every line of both texts in reading order, marked as unchanged, removed or added. */
    public static DiffLine[] compare(String oldText, String newText) {
        String[] oldLines = TextLines.split(oldText);
        String[] newLines = TextLines.split(newText);
        int[] match = match(oldLines, newLines);
        DynArray<DiffLine> result = new DynArray<>();
        int n = 0;
        for (int o = 0; o < oldLines.length; o++) {
            if (match[o] == NOT_MATCHED) {
                result.add(new DiffLine(DiffLine.Kind.REMOVED, oldLines[o], o + 1, 0));
                continue;
            }
            for (; n < match[o]; n++) result.add(new DiffLine(DiffLine.Kind.ADDED, newLines[n], 0, n + 1));
            result.add(new DiffLine(DiffLine.Kind.UNCHANGED, oldLines[o], o + 1, n + 1));
            n++;
        }
        for (; n < newLines.length; n++) result.add(new DiffLine(DiffLine.Kind.ADDED, newLines[n], 0, n + 1));
        return result.toArray(new DiffLine[result.size()]);
    }

    /**
     * Pairs each old line with the new line it became. Entry i is the index of the new line equal
     * to old line i, or -1 if old line i was removed. The indexes that are not -1 always increase,
     * and their number is as large as possible.
     */
    public static int[] match(String[] oldLines, String[] newLines) {
        // Give every different line a number: comparing two numbers is O(1), two lines is not.
        HashTable<Integer> numbers = new HashTable<>();
        int[] oldNumbers = number(oldLines, numbers);
        int[] newNumbers = number(newLines, numbers);

        // A line that the other text does not have can never be paired, so leave it out.
        int[] oldKept = indexesOfShared(oldNumbers, newNumbers, numbers.size());
        int[] newKept = indexesOfShared(newNumbers, oldNumbers, numbers.size());
        LineDiff diff = new LineDiff(pick(oldNumbers, oldKept), pick(newNumbers, newKept));
        diff.solve(0, oldKept.length, 0, newKept.length);

        int[] result = new int[oldLines.length];
        for (int i = 0; i < result.length; i++) result[i] = NOT_MATCHED;
        for (int i = 0; i < oldKept.length; i++)
            if (diff.match[i] != NOT_MATCHED) result[oldKept[i]] = newKept[diff.match[i]];
        return result;
    }

    /** Pairs the lines of old[oldFrom, oldTo) and new[newFrom, newTo). */
    private void solve(int oldFrom, int oldTo, int newFrom, int newTo) {
        while (oldFrom < oldTo && newFrom < newTo && oldTokens[oldFrom] == newTokens[newFrom])
            match[oldFrom++] = newFrom++;
        while (oldFrom < oldTo && newFrom < newTo && oldTokens[oldTo - 1] == newTokens[newTo - 1])
            match[--oldTo] = --newTo;
        if (oldFrom == oldTo || newFrom == newTo) return;

        int oldMiddle = findMiddle(oldFrom, oldTo, newFrom, newTo);
        int newMiddle = middleNew;
        solve(oldFrom, oldMiddle, newFrom, newMiddle);
        solve(oldMiddle, oldTo, newMiddle, newTo);
    }

    /** Second result of {@link #findMiddle}. */
    private int middleNew;

    /**
     * Finds a point on a shortest path, near its middle, by searching from both corners.
     * Returns its old index and leaves its new index in {@link #middleNew}. Each half needs at
     * least one step, so {@link #solve} always gets smaller problems.
     */
    private int findMiddle(int oldFrom, int oldTo, int newFrom, int newTo) {
        int n = oldTo - oldFrom;
        int m = newTo - newFrom;
        int delta = n - m;
        boolean oddDelta = (delta & 1) != 0;
        int zero = forward.length / 2;   // array position of diagonal 0 (diagonal k: x - y = k)
        forward[zero + 1] = 0;
        backward[zero + 1] = 0;

        for (int d = 0; ; d++) {
            for (int k = -d; k <= d; k += 2) {
                if (k < -m || k > n) continue;   // outside the grid
                int x = furthestStart(forward, zero, k, d, n, m);
                int y = x - k;
                while (x < n && y < m && oldTokens[oldFrom + x] == newTokens[newFrom + y]) {
                    x++;
                    y++;
                }
                forward[zero + k] = x;
                int other = delta - k;           // the same diagonal, seen from the other corner
                if (oddDelta && other >= -(d - 1) && other <= d - 1 && x + backward[zero + other] >= n) {
                    middleNew = newFrom + y;
                    return oldFrom + x;
                }
            }
            for (int k = -d; k <= d; k += 2) {
                if (k < -m || k > n) continue;
                int x = furthestStart(backward, zero, k, d, n, m);
                int y = x - k;
                while (x < n && y < m && oldTokens[oldTo - 1 - x] == newTokens[newTo - 1 - y]) {
                    x++;
                    y++;
                }
                backward[zero + k] = x;
                int other = delta - k;
                if (!oddDelta && other >= -d && other <= d && x + forward[zero + other] >= n) {
                    middleNew = newTo - y;
                    return oldTo - x;
                }
            }
        }
    }

    /** Where step d arrives on diagonal k: down from diagonal k + 1, or right from k - 1. */
    private static int furthestStart(int[] reached, int zero, int k, int d, int n, int m) {
        boolean canGoDown = k < d && k + 1 <= n;
        boolean canGoRight = k > -d && k - 1 >= -m;
        if (d == 0) return 0;
        if (!canGoRight) return reached[zero + k + 1];
        if (!canGoDown) return reached[zero + k - 1] + 1;
        return Math.max(reached[zero + k + 1], reached[zero + k - 1] + 1);
    }

    private static int[] number(String[] lines, HashTable<Integer> numbers) {
        int[] result = new int[lines.length];
        for (int i = 0; i < lines.length; i++) {
            Integer number = numbers.get(lines[i]);
            if (number == null) {
                number = numbers.size();
                numbers.put(lines[i], number);
            }
            result[i] = number;
        }
        return result;
    }

    /** Positions in {@code own} whose number also appears in {@code other}. */
    private static int[] indexesOfShared(int[] own, int[] other, int differentLines) {
        boolean[] inOther = new boolean[differentLines];
        for (int number : other) inOther[number] = true;
        int count = 0;
        for (int number : own) if (inOther[number]) count++;
        int[] result = new int[count];
        int next = 0;
        for (int i = 0; i < own.length; i++) if (inOther[own[i]]) result[next++] = i;
        return result;
    }

    private static int[] pick(int[] values, int[] indexes) {
        int[] result = new int[indexes.length];
        for (int i = 0; i < indexes.length; i++) result[i] = values[indexes[i]];
        return result;
    }
}

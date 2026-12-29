package minivcs.diff;

import minivcs.ds.DynArray;

/** Splits a text into lines. */
public final class TextLines {
    private TextLines() {
    }

    /**
     * The lines of {@code text}, each one keeping its line break, so joining them gives back
     * exactly the same text. An empty text has no lines. O(n).
     */
    public static String[] split(String text) {
        DynArray<String> lines = new DynArray<>();
        int start = 0;
        while (start < text.length()) {
            int lineBreak = text.indexOf('\n', start);
            int end = lineBreak < 0 ? text.length() : lineBreak + 1;
            lines.add(text.substring(start, end));
            start = end;
        }
        return lines.toArray(new String[lines.size()]);
    }
}

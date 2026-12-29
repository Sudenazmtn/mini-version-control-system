package minivcs.diff;

/** One line of a diff: a line that was removed, added or left unchanged. */
public final class DiffLine {

    public enum Kind { UNCHANGED, REMOVED, ADDED }

    private final Kind kind;
    private final String text;
    private final int oldNumber;
    private final int newNumber;

    DiffLine(Kind kind, String text, int oldNumber, int newNumber) {
        this.kind = kind;
        this.text = text;
        this.oldNumber = oldNumber;
        this.newNumber = newNumber;
    }

    public Kind kind() {
        return kind;
    }

    /** The line, including its line break if it has one. */
    public String text() {
        return text;
    }

    /** Line number in the old text, starting at 1; 0 for an added line. */
    public int oldNumber() {
        return oldNumber;
    }

    /** Line number in the new text, starting at 1; 0 for a removed line. */
    public int newNumber() {
        return newNumber;
    }
}

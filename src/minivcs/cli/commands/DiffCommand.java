package minivcs.cli.commands;

import java.io.PrintStream;

import minivcs.cli.Arguments;
import minivcs.cli.Command;
import minivcs.cli.CommandContext;
import minivcs.core.Repository;
import minivcs.core.VcsException;
import minivcs.diff.DiffLine;
import minivcs.diff.LineDiff;

/**
 * {@code diff}: line differences of a file. Without a version it compares HEAD with the working
 * area, with one version that version with the working area, with two versions one with the other.
 */
public final class DiffCommand implements Command {

    @Override
    public String name() {
        return "diff";
    }

    @Override
    public String usage() {
        return "<file> [<version> [<version>]]";
    }

    @Override
    public String summary() {
        return "Show added and removed lines of a file";
    }

    @Override
    public boolean changesRepository() {
        return false;
    }

    @Override
    public void execute(CommandContext context, Arguments args) {
        String file = CommandSupport.path(args.require(0, "a file name"));
        args.expectAtMost(3);
        String oldVersion = args.optional(1);
        String newVersion = args.optional(2);
        Repository repo = context.repository();
        String oldText = repo.getFileAtVersion(oldVersion, file);
        String newText = newVersion == null ? repo.readWorkingFile(file) : repo.getFileAtVersion(newVersion, file);
        String oldLabel = oldVersion == null ? "last version" : oldVersion;
        String newLabel = newVersion == null ? "working area" : newVersion;
        if (oldText == null && newText == null)
            throw new VcsException("No file '" + file + "' in " + oldLabel + " or in " + newLabel + ".");

        PrintStream out = context.out();
        out.println("--- " + oldLabel + (oldText == null ? " (no such file)" : ""));
        out.println("+++ " + newLabel + (newText == null ? " (no such file)" : ""));
        print(out, LineDiff.compare(oldText == null ? "" : oldText, newText == null ? "" : newText));
    }

    private static void print(PrintStream out, DiffLine[] lines) {
        int added = 0;
        int removed = 0;
        for (DiffLine line : lines) {
            char sign = ' ';
            if (line.kind() == DiffLine.Kind.ADDED) {
                sign = '+';
                added++;
            } else if (line.kind() == DiffLine.Kind.REMOVED) {
                sign = '-';
                removed++;
            }
            out.println(String.format("%5s %5s %c %s", number(line.oldNumber()), number(line.newNumber()), sign,
                    CommandSupport.withoutLineBreak(line.text())));
            if (sign != ' ' && !line.text().endsWith("\n")) out.println("              (no line break at the end)");
        }
        out.println(added + " added, " + removed + " removed, " + (lines.length - added - removed) + " unchanged");
    }

    private static String number(int lineNumber) {
        return lineNumber == 0 ? "" : String.valueOf(lineNumber);
    }
}

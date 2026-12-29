package minivcs.cli;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;

import minivcs.core.ConflictResolver;

/** Shows both versions of a conflict and asks the user which one to keep. */
final class ConsoleConflictResolver implements ConflictResolver {
    private static final int MAX_ATTEMPTS = 3;

    private final BufferedReader in;
    private final PrintStream out;
    /** When input is piped (scripts, tests) the answer is echoed so the output stays readable. */
    private final boolean echoAnswers = System.console() == null;

    ConsoleConflictResolver(BufferedReader in, PrintStream out) {
        this.in = in;
        this.out = out;
    }

    @Override
    public Choice choose(String fileName, String ours, String theirs, String theirBranch) {
        out.println("CONFLICT in " + fileName + ": both branches changed the same part.");
        printVersion("ours (current branch)", ours);
        printVersion("theirs (" + theirBranch + ")", theirs);
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            out.print("Keep which version of " + fileName + "? [1 = ours, 2 = theirs, q = abort]: ");
            out.flush();
            String answer = readLine();
            if (answer == null) {
                out.println();
                return Choice.ABORT;
            }
            if (echoAnswers) out.println(answer);
            switch (answer) {
                case "1": return Choice.OURS;
                case "2": return Choice.THEIRS;
                case "q": return Choice.ABORT;
                default: out.println("Please type 1, 2 or q.");
            }
        }
        return Choice.ABORT;
    }

    private void printVersion(String label, String content) {
        out.println("----- " + label + " -----");
        if (content == null) out.println("(file deleted)");
        else if (content.isEmpty()) out.println("(no lines)");
        else if (content.endsWith("\n")) out.print(content);
        else out.println(content);
    }

    private String readLine() {
        try {
            String line = in.readLine();
            return line == null ? null : line.trim();
        } catch (IOException e) {
            throw new UncheckedIOException("cannot read the answer", e);
        }
    }
}

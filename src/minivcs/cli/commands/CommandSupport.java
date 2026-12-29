package minivcs.cli.commands;

import java.io.File;

import minivcs.cli.Arguments;
import minivcs.cli.UsageException;
import minivcs.core.Commit;
import minivcs.core.Repository;

/** Small helpers shared by several commands. */
final class CommandSupport {
    private CommandSupport() {
    }

    /** "On branch main at 1a2b3c4d." / "HEAD detached at 1a2b3c4d." */
    static String describeHead(Repository repo) {
        String where = repo.isDetached() ? "HEAD detached" : "On branch " + repo.currentBranch();
        String id = repo.headCommitId();
        return id == null ? where + ", no versions yet." : where + " at " + Commit.shortId(id) + ".";
    }

    /** File names as the repository stores them: '/' between folders, no "./" and no '/' at the end. */
    static String path(String typed) {
        String path = typed.replace(File.separatorChar, '/');
        while (path.startsWith("./") && path.length() > 2) path = path.substring(2);
        while (path.endsWith("/") && path.length() > 1) path = path.substring(0, path.length() - 1);
        return path;
    }

    static String[] paths(String[] typed) {
        String[] paths = new String[typed.length];
        for (int i = 0; i < typed.length; i++) paths[i] = path(typed[i]);
        return paths;
    }

    /** A line without its line break, for printing. */
    static String withoutLineBreak(String line) {
        int end = line.length();
        if (end > 0 && line.charAt(end - 1) == '\n') end--;
        if (end > 0 && line.charAt(end - 1) == '\r') end--;
        return line.substring(0, end);
    }

    /** The optional step count of undo/redo: a whole number of at least 1, default 1. */
    static int parseSteps(Arguments args) {
        args.expectAtMost(1);
        String text = args.optional(0);
        if (text == null) return 1;
        try {
            int steps = Integer.parseInt(text);
            if (steps >= 1) return steps;
        } catch (NumberFormatException ignored) {
            // reported below
        }
        throw new UsageException("The step count must be a whole number of at least 1, not '" + text + "'.");
    }
}

package minivcs.cli.commands;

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

package minivcs.cli.commands;

import java.io.PrintStream;

import minivcs.cli.Arguments;
import minivcs.cli.Command;
import minivcs.cli.CommandContext;
import minivcs.core.Commit;
import minivcs.core.MergeResult;
import minivcs.core.Repository;

/** {@code merge}: merges another branch into the current one. */
public final class MergeCommand implements Command {

    @Override
    public String name() {
        return "merge";
    }

    @Override
    public String usage() {
        return "<branch> [--author <name>]";
    }

    @Override
    public String summary() {
        return "Merge a branch into the current branch";
    }

    @Override
    public String[] valueOptions() {
        return new String[] { "--author" };
    }

    @Override
    public void execute(CommandContext context, Arguments args) {
        String branch = args.require(0, "the branch to merge");
        args.expectAtMost(1);
        String author = args.option("--author", context.defaultAuthor());
        Repository repo = context.repository();
        PrintStream out = context.out();

        MergeResult result = repo.merge(branch, author, context.conflictResolver());
        switch (result.kind()) {
            case ALREADY_UP_TO_DATE:
                out.println("Already up to date.");
                break;
            case FAST_FORWARD:
                out.println("Fast-forward: '" + repo.currentBranch() + "' is now at " + Commit.shortId(result.commitId()));
                break;
            case MERGED:
                Commit merge = repo.findCommit(result.commitId());
                out.println("[" + repo.currentBranch() + " " + merge.shortId() + "] " + merge.message()
                        + " (" + result.conflictsResolved() + " conflict(s) resolved)");
                break;
            default:
                throw new IllegalStateException("unhandled merge result " + result.kind());
        }
    }
}

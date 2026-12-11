package minivcs.cli.commands;

import minivcs.cli.Arguments;
import minivcs.cli.Command;
import minivcs.cli.CommandContext;
import minivcs.core.Commit;
import minivcs.core.Repository;

/** {@code commit}: records the marked files as a new version. */
public final class CommitCommand implements Command {

    @Override
    public String name() {
        return "commit";
    }

    @Override
    public String usage() {
        return "-m <message> [--author <name>]";
    }

    @Override
    public String summary() {
        return "Record the marked files as a new version";
    }

    @Override
    public String[] valueOptions() {
        return new String[] { "-m", "--author" };
    }

    @Override
    public void execute(CommandContext context, Arguments args) {
        args.expectAtMost(0);
        String message = args.requireOption("-m", "a message");
        String author = args.option("--author", context.defaultAuthor());
        Repository repo = context.repository();
        Commit commit = repo.commit(message, author);
        context.out().println("[" + repo.currentBranch() + " " + commit.shortId() + "] " + commit.message());
    }
}

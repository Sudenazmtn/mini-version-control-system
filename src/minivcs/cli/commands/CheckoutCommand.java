package minivcs.cli.commands;

import minivcs.cli.Arguments;
import minivcs.cli.Command;
import minivcs.cli.CommandContext;
import minivcs.core.Commit;
import minivcs.core.Repository;

/** {@code checkout}: switches to a branch, or restores the files of an older version. */
public final class CheckoutCommand implements Command {

    @Override
    public String name() {
        return "checkout";
    }

    @Override
    public String usage() {
        return "<branch | version>";
    }

    @Override
    public String summary() {
        return "Switch to a branch or restore an older version";
    }

    @Override
    public void execute(CommandContext context, Arguments args) {
        String target = args.require(0, "a branch or version");
        args.expectAtMost(1);
        Repository repo = context.repository();
        repo.checkout(target);
        if (repo.isDetached()) {
            Commit head = repo.findCommit(repo.headCommitId());
            context.out().println("HEAD is now at " + head.shortId() + " " + head.message());
        } else {
            context.out().println("Switched to branch '" + repo.currentBranch() + "'");
        }
    }
}

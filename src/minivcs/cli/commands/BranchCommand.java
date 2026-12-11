package minivcs.cli.commands;

import java.io.PrintStream;

import minivcs.cli.Arguments;
import minivcs.cli.Command;
import minivcs.cli.CommandContext;
import minivcs.core.Commit;
import minivcs.core.Repository;

/** {@code branch}: lists, creates or deletes branches. */
public final class BranchCommand implements Command {
    private static final String DELETE = "-d";

    @Override
    public String name() {
        return "branch";
    }

    @Override
    public String usage() {
        return "[<name> | -d <name>]";
    }

    @Override
    public String summary() {
        return "List, create or delete branches";
    }

    @Override
    public String[] flags() {
        return new String[] { DELETE };
    }

    @Override
    public void execute(CommandContext context, Arguments args) {
        args.expectAtMost(1);
        Repository repo = context.repository();
        PrintStream out = context.out();
        if (args.has(DELETE)) {
            String name = args.require(0, "the branch to delete");
            repo.deleteBranch(name);
            out.println("Deleted branch '" + name + "'");
        } else if (args.count() == 1) {
            String name = args.optional(0);
            String tip = repo.createBranch(name);
            out.println("Created branch '" + name + "' at " + Commit.shortId(tip));
        } else {
            list(repo, out);
        }
    }

    private static void list(Repository repo, PrintStream out) {
        String current = repo.currentBranch();
        for (String branch : repo.branchNames())
            out.println((branch.equals(current) ? "* " : "  ") + branch + "  " + Commit.shortId(repo.branchTip(branch)));
        if (current != null && repo.branchTip(current) == null)
            out.println("* " + current + "  (no versions yet)");
        if (repo.isDetached())
            out.println("* (HEAD detached at " + Commit.shortId(repo.headCommitId()) + ")");
    }
}

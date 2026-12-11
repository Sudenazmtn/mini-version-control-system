package minivcs.cli.commands;

import minivcs.cli.Arguments;
import minivcs.cli.Command;
import minivcs.cli.CommandContext;
import minivcs.core.Commit;
import minivcs.core.Repository;

/** {@code log}: history of the current branch, of a given version, or of all branches as a graph. */
public final class LogCommand implements Command {
    private static final String GRAPH = "--graph";

    @Override
    public String name() {
        return "log";
    }

    @Override
    public String usage() {
        return "[<version>] [--graph]";
    }

    @Override
    public String summary() {
        return "Show history (--graph: all branches)";
    }

    @Override
    public String[] flags() {
        return new String[] { GRAPH };
    }

    @Override
    public boolean changesRepository() {
        return false;
    }

    @Override
    public void execute(CommandContext context, Arguments args) {
        Repository repo = context.repository();
        if (args.has(GRAPH)) {
            args.expectAtMost(0);
            if (repo.allCommits().length == 0) context.out().println("No versions recorded yet.");
            else HistoryPrinter.printGraph(context.out(), repo);
            return;
        }
        args.expectAtMost(1);
        Commit[] history = repo.history(args.optional(0));
        if (history.length == 0) context.out().println("No versions recorded yet.");
        else HistoryPrinter.printList(context.out(), history);
    }
}

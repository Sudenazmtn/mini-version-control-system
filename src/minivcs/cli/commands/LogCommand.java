package minivcs.cli.commands;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;

import minivcs.cli.Arguments;
import minivcs.cli.Command;
import minivcs.cli.CommandContext;
import minivcs.cli.UsageException;
import minivcs.core.Commit;
import minivcs.core.HistoryFilter;
import minivcs.core.Repository;

/** {@code log}: history of the current branch, of a given version, or of all branches as a graph. */
public final class LogCommand implements Command {
    private static final String GRAPH = "--graph";
    private static final String AUTHOR = "--author";
    private static final String SINCE = "--since";
    private static final String UNTIL = "--until";
    private static final String FILE = "--file";

    @Override
    public String name() {
        return "log";
    }

    @Override
    public String usage() {
        return "[<version>] [--graph] [--author <name>] [--since <date>] [--until <date>] [--file <file>]";
    }

    @Override
    public String summary() {
        return "Show history (--graph: all branches); dates are yyyy-mm-dd";
    }

    @Override
    public String[] flags() {
        return new String[] { GRAPH };
    }

    @Override
    public String[] valueOptions() {
        return new String[] { AUTHOR, SINCE, UNTIL, FILE };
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
            if (hasFilter(args)) throw new UsageException("--graph shows everything and cannot be filtered.");
            if (repo.allCommits().length == 0) context.out().println("No versions recorded yet.");
            else HistoryPrinter.printGraph(context.out(), repo);
            return;
        }
        args.expectAtMost(1);
        Commit[] history = repo.history(args.optional(0), filterFrom(args));
        if (history.length == 0)
            context.out().println(hasFilter(args) ? "No versions match." : "No versions recorded yet.");
        else HistoryPrinter.printList(context.out(), history);
    }

    private static boolean hasFilter(Arguments args) {
        return args.option(AUTHOR, null) != null || args.option(SINCE, null) != null
                || args.option(UNTIL, null) != null || args.option(FILE, null) != null;
    }

    private static HistoryFilter filterFrom(Arguments args) {
        HistoryFilter filter = new HistoryFilter();
        String author = args.option(AUTHOR, null);
        String since = args.option(SINCE, null);
        String until = args.option(UNTIL, null);
        String file = args.option(FILE, null);
        if (author != null) filter.byAuthor(author);
        if (since != null) filter.from(startOfDay(since, 0));
        if (until != null) filter.before(startOfDay(until, 1));   // the last day is included
        if (file != null) filter.touching(CommandSupport.path(file));
        return filter;
    }

    private static long startOfDay(String date, int daysLater) {
        try {
            return LocalDate.parse(date).plusDays(daysLater).atStartOfDay(ZoneId.systemDefault())
                    .toInstant().toEpochMilli();
        } catch (DateTimeException | ArithmeticException e) {
            throw new UsageException("Not a date: '" + date + "'. Write it as 2026-12-29.");
        }
    }
}

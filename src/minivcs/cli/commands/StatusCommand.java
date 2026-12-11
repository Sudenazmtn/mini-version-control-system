package minivcs.cli.commands;

import java.io.PrintStream;

import minivcs.cli.Arguments;
import minivcs.cli.Command;
import minivcs.cli.CommandContext;
import minivcs.core.StatusReport;

/** {@code status}: shows marked, modified, deleted and untracked files. */
public final class StatusCommand implements Command {

    @Override
    public String name() {
        return "status";
    }

    @Override
    public String usage() {
        return "";
    }

    @Override
    public String summary() {
        return "Show marked, modified and untracked files";
    }

    @Override
    public boolean changesRepository() {
        return false;
    }

    @Override
    public void execute(CommandContext context, Arguments args) {
        args.expectAtMost(0);
        PrintStream out = context.out();
        StatusReport status = context.repository().status();
        out.println(CommandSupport.describeHead(context.repository()));
        printSection(out, "Marked for recording:", status.staged());
        printSection(out, "Modified (not marked):", status.modified());
        printSection(out, "Deleted (not marked):", status.deleted());
        printSection(out, "Untracked:", status.untracked());
        if (status.isClean()) out.println("Nothing to report, working area is clean.");
    }

    private static void printSection(PrintStream out, String title, String[] files) {
        if (files.length == 0) return;
        out.println(title);
        for (String file : files) out.println("    " + file);
    }
}

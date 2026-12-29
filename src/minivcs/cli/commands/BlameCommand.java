package minivcs.cli.commands;

import minivcs.cli.Arguments;
import minivcs.cli.Command;
import minivcs.cli.CommandContext;
import minivcs.core.BlameLine;
import minivcs.core.Commit;

/** {@code blame}: the version and author that introduced each line of a file. */
public final class BlameCommand implements Command {

    @Override
    public String name() {
        return "blame";
    }

    @Override
    public String usage() {
        return "<file> [<version>]";
    }

    @Override
    public String summary() {
        return "Show who introduced each line of a file";
    }

    @Override
    public boolean changesRepository() {
        return false;
    }

    @Override
    public void execute(CommandContext context, Arguments args) {
        String file = CommandSupport.path(args.require(0, "a file name"));
        args.expectAtMost(2);
        BlameLine[] lines = context.repository().blame(args.optional(1), file);
        if (lines.length == 0) context.out().println(file + " is empty.");
        for (int i = 0; i < lines.length; i++) {
            Commit commit = lines[i].commit();
            context.out().println(String.format("%s %-12s %4d  %s", commit.shortId(), commit.author(), i + 1,
                    CommandSupport.withoutLineBreak(lines[i].text())));
        }
    }
}

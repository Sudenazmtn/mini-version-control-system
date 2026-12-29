package minivcs.cli.commands;

import minivcs.cli.Arguments;
import minivcs.cli.Command;
import minivcs.cli.CommandContext;
import minivcs.ds.StringSet;

/** {@code unstage}: cancels the marking of files. */
public final class UnstageCommand implements Command {

    @Override
    public String name() {
        return "unstage";
    }

    @Override
    public String usage() {
        return "<file>...";
    }

    @Override
    public String summary() {
        return "Cancel the marking of files";
    }

    @Override
    public void execute(CommandContext context, Arguments args) {
        String[] files = CommandSupport.paths(args.requireAtLeastOne("a file name"));
        StringSet unmarked = StringSet.of(context.repository().unstage(files));
        for (String file : files)
            context.out().println(unmarked.contains(file) ? "Unmarked " + file : file + " is not marked.");
    }
}

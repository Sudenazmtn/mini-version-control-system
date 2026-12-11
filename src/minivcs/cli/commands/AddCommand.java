package minivcs.cli.commands;

import minivcs.cli.Arguments;
import minivcs.cli.Command;
import minivcs.cli.CommandContext;
import minivcs.ds.StringSet;

/** {@code add}: marks files for the next version. */
public final class AddCommand implements Command {

    @Override
    public String name() {
        return "add";
    }

    @Override
    public String usage() {
        return "<file>...";
    }

    @Override
    public String summary() {
        return "Mark changed, new or deleted files for recording";
    }

    @Override
    public void execute(CommandContext context, Arguments args) {
        String[] files = args.requireAtLeastOne("a file name");
        StringSet marked = StringSet.of(context.repository().add(files));
        for (String file : files)
            context.out().println(marked.contains(file) ? "Marked " + file : "No changes to record in " + file);
    }
}

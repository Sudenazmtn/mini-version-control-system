package minivcs.cli.commands;

import java.io.File;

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
        return "<file or folder>...";
    }

    @Override
    public String summary() {
        return "Mark changed, new or deleted files for recording";
    }

    @Override
    public void execute(CommandContext context, Arguments args) {
        String[] names = CommandSupport.paths(args.requireAtLeastOne("a file name"));
        String[] added = context.repository().add(names);
        StringSet marked = StringSet.of(added);
        for (String file : added) context.out().println("Marked " + file);
        for (String name : names) {
            boolean folder = name.equals(".") || new File(context.workingDirectory(), name).isDirectory();
            if (!marked.contains(name) && !(folder && added.length > 0))
                context.out().println("No changes to record in " + name);
        }
    }
}

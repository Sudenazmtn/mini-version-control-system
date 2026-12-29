package minivcs.cli.commands;

import java.io.File;

import minivcs.cli.Arguments;
import minivcs.cli.Command;
import minivcs.cli.CommandContext;
import minivcs.core.Repository;

/** {@code init}: creates a repository in the current folder, empty or from a saved state file. */
public final class InitCommand implements Command {
    private static final String FROM = "--from";

    @Override
    public String name() {
        return "init";
    }

    @Override
    public String usage() {
        return "[--from <state file>]";
    }

    @Override
    public String summary() {
        return "Create a repository (--from: load a saved one)";
    }

    @Override
    public String[] valueOptions() {
        return new String[] { FROM };
    }

    @Override
    public boolean requiresRepository() {
        return false;
    }

    @Override
    public void execute(CommandContext context, Arguments args) {
        args.expectAtMost(0);
        String source = args.option(FROM, null);
        if (source != null) {
            File file = new File(source);
            if (!file.isAbsolute()) file = new File(context.workingDirectory(), source);
            if (Repository.initFrom(context.workingDirectory(), file))
                context.out().println("Loaded repository from " + source);
            else
                context.out().println("A repository already exists here.");
            return;
        }
        if (Repository.init(context.workingDirectory()))
            context.out().println("Initialized empty repository in " + Repository.METADATA_DIR + "/");
        else
            context.out().println("A repository already exists here.");
    }
}

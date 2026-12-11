package minivcs.cli.commands;

import minivcs.cli.Arguments;
import minivcs.cli.Command;
import minivcs.cli.CommandContext;
import minivcs.core.Repository;

/** {@code init}: creates an empty repository in the current folder. */
public final class InitCommand implements Command {

    @Override
    public String name() {
        return "init";
    }

    @Override
    public String usage() {
        return "";
    }

    @Override
    public String summary() {
        return "Create an empty repository in this folder";
    }

    @Override
    public boolean requiresRepository() {
        return false;
    }

    @Override
    public void execute(CommandContext context, Arguments args) {
        args.expectAtMost(0);
        if (Repository.init(context.workingDirectory()))
            context.out().println("Initialized empty repository in " + Repository.METADATA_DIR + "/");
        else
            context.out().println("A repository already exists here.");
    }
}

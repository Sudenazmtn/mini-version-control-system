package minivcs.cli.commands;

import minivcs.cli.Arguments;
import minivcs.cli.Command;
import minivcs.cli.CommandContext;
import minivcs.core.Repository;

/** {@code redo}: redoes the last undone operation(s). */
public final class RedoCommand implements Command {

    @Override
    public String name() {
        return "redo";
    }

    @Override
    public String usage() {
        return "[<steps>]";
    }

    @Override
    public String summary() {
        return "Redo the last undone operation (or the last <steps>)";
    }

    @Override
    public void execute(CommandContext context, Arguments args) {
        int steps = CommandSupport.parseSteps(args);
        Repository repo = context.repository();
        for (int i = 0; i < steps; i++) {
            if (!repo.redo()) {
                context.out().println("Nothing to redo.");
                return;
            }
            repo.save(); // a later step may fail; the files on disk already match this one
            context.out().println("Redone. " + CommandSupport.describeHead(repo));
        }
    }
}

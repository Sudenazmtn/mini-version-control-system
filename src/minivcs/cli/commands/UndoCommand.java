package minivcs.cli.commands;

import minivcs.cli.Arguments;
import minivcs.cli.Command;
import minivcs.cli.CommandContext;
import minivcs.core.Repository;

/** {@code undo}: undoes the last repository operation(s). */
public final class UndoCommand implements Command {

    @Override
    public String name() {
        return "undo";
    }

    @Override
    public String usage() {
        return "[<steps>]";
    }

    @Override
    public String summary() {
        return "Undo the last operation (or the last <steps>)";
    }

    @Override
    public void execute(CommandContext context, Arguments args) {
        int steps = CommandSupport.parseSteps(args);
        Repository repo = context.repository();
        for (int i = 0; i < steps; i++) {
            if (!repo.undo()) {
                context.out().println("Nothing to undo.");
                return;
            }
            context.out().println("Undone. " + CommandSupport.describeHead(repo));
        }
    }
}

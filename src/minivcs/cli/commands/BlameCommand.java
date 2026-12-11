package minivcs.cli.commands;

import minivcs.cli.Arguments;
import minivcs.cli.Command;
import minivcs.cli.CommandContext;
import minivcs.core.VcsException;

/** {@code blame} (bonus): the version and author that introduced each line of a file. */
public final class BlameCommand implements Command {

    @Override
    public String name() {
        return "blame";
    }

    @Override
    public String usage() {
        return "<file>";
    }

    @Override
    public String summary() {
        return "Show who introduced each line of a file (bonus)";
    }

    @Override
    public boolean changesRepository() {
        return false;
    }

    @Override
    public void execute(CommandContext context, Arguments args) {
        // TODO (bonus): walk the history of the file and attribute each line using the diff.
        throw new VcsException("'blame' is not implemented yet.");
    }
}

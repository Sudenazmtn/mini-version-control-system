package minivcs.cli.commands;

import minivcs.cli.Arguments;
import minivcs.cli.Command;
import minivcs.cli.CommandContext;
import minivcs.core.VcsException;

/**
 * {@code diff}: line differences of a file between two versions, or between the working area and
 * the last version.
 *
 * <p>Owner: Melike (Kişi B). File contents come from
 * {@link minivcs.core.Repository#getFileAtVersion} and {@link minivcs.core.Repository#readWorkingFile};
 * the algorithm belongs in the {@code minivcs.diff} package.
 */
public final class DiffCommand implements Command {

    @Override
    public String name() {
        return "diff";
    }

    @Override
    public String usage() {
        return "<file> [<version> [<version>]]";
    }

    @Override
    public String summary() {
        return "Show added and removed lines of a file";
    }

    @Override
    public boolean changesRepository() {
        return false;
    }

    @Override
    public void execute(CommandContext context, Arguments args) {
        // TODO (Melike): working area vs HEAD with one argument, version vs version with three.
        throw new VcsException("'diff' is not implemented yet.");
    }
}

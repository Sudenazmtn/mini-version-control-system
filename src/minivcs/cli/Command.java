package minivcs.cli;

/**
 * One command of the command-line interface. Commands parse nothing themselves: they receive
 * already split {@link Arguments}, call the {@link minivcs.core.Repository} and print the result.
 */
public interface Command {

    /** The word typed to run the command, e.g. {@code "commit"}. */
    String name();

    /** The arguments part of the usage line, e.g. {@code "-m <message> [--author <name>]"}. */
    String usage();

    /** One line describing what the command does. */
    String summary();

    /** Options that take a value, e.g. {@code -m}. */
    default String[] valueOptions() {
        return new String[0];
    }

    /** Options without a value, e.g. {@code --graph}. */
    default String[] flags() {
        return new String[0];
    }

    /** False only for {@code init}, which runs before a repository exists. */
    default boolean requiresRepository() {
        return true;
    }

    /** False for commands that only read, so the repository is not saved again after them. */
    default boolean changesRepository() {
        return true;
    }

    void execute(CommandContext context, Arguments args);
}

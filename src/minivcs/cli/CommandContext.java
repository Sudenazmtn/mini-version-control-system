package minivcs.cli;

import java.io.BufferedReader;
import java.io.File;
import java.io.PrintStream;

import minivcs.core.ConflictResolver;
import minivcs.core.Repository;

/** What a command needs from its surroundings: the repository, the folder and the console. */
public final class CommandContext {
    private static final String UNKNOWN_AUTHOR = "unknown";

    private final File workingDirectory;
    private final PrintStream out;
    private final BufferedReader in;
    private Repository repository;

    CommandContext(File workingDirectory, PrintStream out, BufferedReader in) {
        this.workingDirectory = workingDirectory;
        this.out = out;
        this.in = in;
    }

    void openRepository(Repository repository) {
        this.repository = repository;
    }

    public Repository repository() {
        if (repository == null) throw new IllegalStateException("no repository is open");
        return repository;
    }

    public File workingDirectory() {
        return workingDirectory;
    }

    public PrintStream out() {
        return out;
    }

    /** Asks the user on the console which version to keep when a merge conflicts. */
    public ConflictResolver conflictResolver() {
        return new ConsoleConflictResolver(in, out);
    }

    /** The author recorded when no {@code --author} is given: the operating system user name. */
    public String defaultAuthor() {
        String user = System.getProperty("user.name");
        return user == null || user.isEmpty() ? UNKNOWN_AUTHOR : user;
    }
}

package minivcs.cli;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

import minivcs.core.Repository;
import minivcs.core.VcsException;

/**
 * Command-line entry point. Runs one command per invocation in the current folder:
 * opens the repository, runs the command, saves the repository. Errors are printed as a
 * readable message on standard error and never as a stack trace.
 *
 * <p>Exit codes: 0 success, 1 the operation failed, 2 the command was typed wrongly.
 */
public final class Main {
    private static final int EXIT_OK = 0;
    private static final int EXIT_FAILED = 1;
    private static final int EXIT_USAGE = 2;
    private static final String PROGRAM = "minivcs";

    private Main() {
    }

    public static void main(String[] argv) {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        File workingDirectory = new File(System.getProperty("user.dir"));
        int exitCode = run(argv, workingDirectory, System.out, System.err, in);
        if (exitCode != EXIT_OK) System.exit(exitCode);
    }

    static int run(String[] argv, File workingDirectory, PrintStream out, PrintStream err, BufferedReader in) {
        CommandRegistry registry = CommandRegistry.withAllCommands();
        if (argv.length == 0) {
            printUsage(err, registry);
            return EXIT_USAGE;
        }
        if (argv[0].equals("help") || argv[0].equals("--help")) {
            printUsage(out, registry);
            return EXIT_OK;
        }
        Command command = registry.find(argv[0]);
        if (command == null) {
            err.println("error: unknown command '" + argv[0] + "'");
            printUsage(err, registry);
            return EXIT_USAGE;
        }

        try {
            Arguments args = Arguments.parse(argv, 1, command.valueOptions(), command.flags());
            CommandContext context = new CommandContext(workingDirectory, out, in);
            if (command.requiresRepository()) context.openRepository(Repository.open(workingDirectory));
            command.execute(context, args);
            if (command.requiresRepository() && command.changesRepository()) context.repository().save();
            return EXIT_OK;
        } catch (UsageException e) {
            err.println("error: " + e.getMessage());
            err.println("usage: " + PROGRAM + " " + usageLine(command));
            return EXIT_USAGE;
        } catch (VcsException e) {
            err.println("error: " + e.getMessage());
            return EXIT_FAILED;
        } catch (UncheckedIOException e) {
            err.println("error: " + e.getMessage() + " (" + e.getCause().getMessage() + ")");
            return EXIT_FAILED;
        } catch (RuntimeException e) {
            err.println("internal error: " + e);
            return EXIT_FAILED;
        }
    }

    private static void printUsage(PrintStream stream, CommandRegistry registry) {
        stream.println("usage: " + PROGRAM + " <command> [arguments]");
        stream.println();
        stream.println("commands:");
        for (Command command : registry.all()) {
            stream.println("  " + usageLine(command));
            stream.println("        " + command.summary());
        }
    }

    private static String usageLine(Command command) {
        return command.usage().isEmpty() ? command.name() : command.name() + " " + command.usage();
    }
}

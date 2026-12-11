package minivcs.cli;

import minivcs.cli.commands.AddCommand;
import minivcs.cli.commands.BlameCommand;
import minivcs.cli.commands.BranchCommand;
import minivcs.cli.commands.CheckoutCommand;
import minivcs.cli.commands.CommitCommand;
import minivcs.cli.commands.DiffCommand;
import minivcs.cli.commands.InitCommand;
import minivcs.cli.commands.LogCommand;
import minivcs.cli.commands.MergeCommand;
import minivcs.cli.commands.RedoCommand;
import minivcs.cli.commands.StatusCommand;
import minivcs.cli.commands.UndoCommand;
import minivcs.cli.commands.UnstageCommand;
import minivcs.ds.DynArray;
import minivcs.ds.HashTable;

/** All commands, found by name in O(1) and listed in the order they were registered. */
public final class CommandRegistry {
    private final HashTable<Command> byName = new HashTable<>();
    private final DynArray<Command> inOrder = new DynArray<>();

    public static CommandRegistry withAllCommands() {
        CommandRegistry registry = new CommandRegistry();
        registry.register(new InitCommand());
        registry.register(new AddCommand());
        registry.register(new UnstageCommand());
        registry.register(new CommitCommand());
        registry.register(new StatusCommand());
        registry.register(new LogCommand());
        registry.register(new CheckoutCommand());
        registry.register(new BranchCommand());
        registry.register(new MergeCommand());
        registry.register(new DiffCommand());
        registry.register(new UndoCommand());
        registry.register(new RedoCommand());
        registry.register(new BlameCommand());
        return registry;
    }

    public void register(Command command) {
        if (byName.containsKey(command.name()))
            throw new IllegalArgumentException("command registered twice: " + command.name());
        byName.put(command.name(), command);
        inOrder.add(command);
    }

    /** The command with this name, or null. */
    public Command find(String name) {
        return byName.get(name);
    }

    public Iterable<Command> all() {
        return inOrder;
    }
}

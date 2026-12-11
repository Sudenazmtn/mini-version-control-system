package minivcs.cli;

import minivcs.ds.DynArray;
import minivcs.ds.HashTable;
import minivcs.ds.StringSet;

/** The arguments of one command, split into positional arguments, valued options and flags. */
public final class Arguments {
    private final DynArray<String> positionals = new DynArray<>();
    private final HashTable<String> options = new HashTable<>();
    private final StringSet flags = new StringSet();

    private Arguments() {
    }

    /**
     * Splits {@code tokens[from..]}. A token listed in {@code valueOptions} takes the next token as
     * its value ({@code -m "message"}); a token listed in {@code flagNames} is a flag
     * ({@code --graph}); any other token starting with '-' is rejected; the rest are positional.
     *
     * @throws UsageException for an unknown option or an option missing its value
     */
    public static Arguments parse(String[] tokens, int from, String[] valueOptions, String[] flagNames) {
        StringSet takesValue = StringSet.of(valueOptions);
        StringSet isFlag = StringSet.of(flagNames);
        Arguments args = new Arguments();
        for (int i = from; i < tokens.length; i++) {
            String token = tokens[i];
            if (takesValue.contains(token)) {
                if (i + 1 >= tokens.length) throw new UsageException(token + " needs a value.");
                args.options.put(token, tokens[++i]);
            } else if (isFlag.contains(token)) {
                args.flags.add(token);
            } else if (token.length() > 1 && token.startsWith("-")) {
                throw new UsageException("Unknown option: " + token);
            } else {
                args.positionals.add(token);
            }
        }
        return args;
    }

    public int count() {
        return positionals.size();
    }

    /** The positional argument at {@code index}, or null if there is none. */
    public String optional(int index) {
        return index < positionals.size() ? positionals.get(index) : null;
    }

    public String require(int index, String description) {
        String value = optional(index);
        if (value == null) throw new UsageException("Missing " + description + ".");
        return value;
    }

    /** All positional arguments; at least one is required. */
    public String[] requireAtLeastOne(String description) {
        if (positionals.isEmpty()) throw new UsageException("Missing " + description + ".");
        return positionals.toArray(new String[positionals.size()]);
    }

    public void expectAtMost(int count) {
        if (positionals.size() > count) throw new UsageException("Too many arguments.");
    }

    public String option(String name, String fallback) {
        String value = options.get(name);
        return value != null ? value : fallback;
    }

    public String requireOption(String name, String description) {
        String value = options.get(name);
        if (value == null) throw new UsageException("Missing " + description + " (" + name + ").");
        return value;
    }

    public boolean has(String flag) {
        return flags.contains(flag);
    }
}

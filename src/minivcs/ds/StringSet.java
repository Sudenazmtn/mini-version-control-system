package minivcs.ds;

/** Set of strings on top of {@link HashTable}: add, contains and remove are O(1) on average. */
public final class StringSet {
    private final HashTable<Boolean> table = new HashTable<>();

    public static StringSet of(String[] values) {
        StringSet set = new StringSet();
        for (String value : values) set.add(value);
        return set;
    }

    /** Adds the value and returns true if it was not already present. */
    public boolean add(String value) {
        if (table.containsKey(value)) return false;
        table.put(value, Boolean.TRUE);
        return true;
    }

    public boolean contains(String value) {
        return table.containsKey(value);
    }

    public boolean remove(String value) {
        return table.remove(value) != null;
    }

    public int size() {
        return table.size();
    }

    public boolean isEmpty() {
        return table.isEmpty();
    }

    /** The values in alphabetical order. O(n log n). */
    public String[] sorted() {
        return table.sortedKeys();
    }
}

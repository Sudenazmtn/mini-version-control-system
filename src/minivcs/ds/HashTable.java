package minivcs.ds;

/**
 * Hash table from {@code String} keys to values, using separate chaining.
 *
 * <p>Each bucket holds a linked list of the entries whose key hashes to it. When the table holds
 * more entries than 3/4 of its bucket count, the bucket array doubles, which keeps the chains
 * short: {@code get}, {@code put}, {@code remove} and {@code containsKey} run in O(1) on average
 * and O(n) in the worst case (every key in one bucket). A resize costs O(n) but happens rarely
 * enough that {@code put} stays O(1) amortized.
 *
 * <p>Null keys and null values are rejected, so {@code get} returning null always means
 * "no such key".
 *
 * @param <V> the value type
 */
public final class HashTable<V> {
    private static final int INITIAL_BUCKETS = 16;
    private static final int MAX_LOAD_NUMERATOR = 3;
    private static final int MAX_LOAD_DENOMINATOR = 4;

    private static final class Entry<V> {
        final String key;
        V value;
        Entry<V> next;

        Entry(String key, V value, Entry<V> next) {
            this.key = key;
            this.value = value;
            this.next = next;
        }
    }

    private Entry<V>[] buckets = newBuckets(INITIAL_BUCKETS);
    private int size;

    public V get(String key) {
        Entry<V> entry = find(key);
        return entry == null ? null : entry.value;
    }

    public boolean containsKey(String key) {
        return find(key) != null;
    }

    public void put(String key, V value) {
        if (value == null) throw new IllegalArgumentException("null values are not allowed");
        Entry<V> existing = find(key);
        if (existing != null) {
            existing.value = value;
            return;
        }
        int index = indexFor(key, buckets.length);
        buckets[index] = new Entry<>(key, value, buckets[index]);
        size++;
        if (size * MAX_LOAD_DENOMINATOR > buckets.length * MAX_LOAD_NUMERATOR) resize();
    }

    /** Removes the key and returns its value, or null if it was not present. */
    public V remove(String key) {
        int index = indexFor(key, buckets.length);
        Entry<V> previous = null;
        for (Entry<V> e = buckets[index]; e != null; previous = e, e = e.next) {
            if (e.key.equals(key)) {
                if (previous == null) buckets[index] = e.next;
                else previous.next = e.next;
                size--;
                return e.value;
            }
        }
        return null;
    }

    public int size() {
        return size;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public void clear() {
        buckets = newBuckets(INITIAL_BUCKETS);
        size = 0;
    }

    /** All keys, in no particular order. O(n). */
    public String[] keys() {
        String[] keys = new String[size];
        int k = 0;
        for (Entry<V> head : buckets)
            for (Entry<V> e = head; e != null; e = e.next) keys[k++] = e.key;
        return keys;
    }

    /** All keys in alphabetical order. O(n log n). */
    public String[] sortedKeys() {
        String[] keys = keys();
        Sorter.sort(keys);
        return keys;
    }

    /** A shallow copy: a new table holding the same keys and the same value references. O(n). */
    public HashTable<V> copy() {
        HashTable<V> copy = new HashTable<>();
        for (Entry<V> head : buckets)
            for (Entry<V> e = head; e != null; e = e.next) copy.put(e.key, e.value);
        return copy;
    }

    /** True when both tables map exactly the same keys to equal values. O(n). */
    public boolean sameEntriesAs(HashTable<V> other) {
        if (other.size != size) return false;
        for (Entry<V> head : buckets)
            for (Entry<V> e = head; e != null; e = e.next) {
                V theirs = other.get(e.key);
                if (theirs == null || !theirs.equals(e.value)) return false;
            }
        return true;
    }

    private Entry<V> find(String key) {
        if (key == null) throw new IllegalArgumentException("null keys are not allowed");
        for (Entry<V> e = buckets[indexFor(key, buckets.length)]; e != null; e = e.next)
            if (e.key.equals(key)) return e;
        return null;
    }

    private void resize() {
        Entry<V>[] old = buckets;
        buckets = newBuckets(old.length * 2);
        for (Entry<V> head : old) {
            Entry<V> e = head;
            while (e != null) {
                Entry<V> next = e.next;
                int index = indexFor(e.key, buckets.length);
                e.next = buckets[index];
                buckets[index] = e;
                e = next;
            }
        }
    }

    /** Polynomial string hash (base 31); the high bits are folded in so small tables use them too. */
    private static int indexFor(String key, int bucketCount) {
        int h = 0;
        for (int i = 0; i < key.length(); i++) h = 31 * h + key.charAt(i);
        h ^= h >>> 16;
        return (h & 0x7fffffff) % bucketCount;
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private static <V> Entry<V>[] newBuckets(int count) {
        return (Entry<V>[]) new Entry[count];
    }
}

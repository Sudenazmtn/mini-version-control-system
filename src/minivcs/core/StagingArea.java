package minivcs.core;

import minivcs.ds.HashTable;

/**
 * The files marked for the next version: file name to blob id, or to {@link #DELETION} when
 * the file is to be removed. A hash table keeps marking and checking O(1) per file, so status
 * stays fast with thousands of files.
 */
final class StagingArea {
    /** Entry meaning "remove this file in the next version". Blob ids are hex, so it never clashes. */
    static final String DELETION = "-";

    private final HashTable<String> entries;

    StagingArea() {
        this(new HashTable<String>());
    }

    private StagingArea(HashTable<String> entries) {
        this.entries = entries;
    }

    void stage(String fileName, String blobIdOrDeletion) {
        entries.put(fileName, blobIdOrDeletion);
    }

    /** Returns true if the file was marked. */
    boolean unstage(String fileName) {
        return entries.remove(fileName) != null;
    }

    boolean contains(String fileName) {
        return entries.containsKey(fileName);
    }

    /** The blob id (or {@link #DELETION}) marked for the file, or null if it is not marked. */
    String entryOf(String fileName) {
        return entries.get(fileName);
    }

    boolean isDeletion(String fileName) {
        return DELETION.equals(entries.get(fileName));
    }

    String[] fileNames() {
        return entries.sortedKeys();
    }

    boolean isEmpty() {
        return entries.isEmpty();
    }

    void clear() {
        entries.clear();
    }

    StagingArea copy() {
        return new StagingArea(entries.copy());
    }

    boolean sameAs(StagingArea other) {
        return entries.sameEntriesAs(other.entries);
    }
}

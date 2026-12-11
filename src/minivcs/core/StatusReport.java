package minivcs.core;

import minivcs.ds.DynArray;
import minivcs.ds.StringSet;

/** The state of the working area compared with HEAD and the marked files. Every list is alphabetical. */
public final class StatusReport {
    private final DynArray<String> staged = new DynArray<>();
    private final DynArray<String> modified = new DynArray<>();
    private final DynArray<String> deleted = new DynArray<>();
    private final DynArray<String> untracked = new DynArray<>();
    private final StringSet untrackedNames = new StringSet();

    StatusReport() {
    }

    void addStaged(String name) {
        staged.add(name);
    }

    void addModified(String name) {
        modified.add(name);
    }

    void addDeleted(String name) {
        deleted.add(name);
    }

    void addUntracked(String name) {
        untracked.add(name);
        untrackedNames.add(name);
    }

    /** Files marked for the next version (new, changed or to be removed). */
    public String[] staged() {
        return toArray(staged);
    }

    /** Tracked files whose content differs from what is recorded or marked. */
    public String[] modified() {
        return toArray(modified);
    }

    /** Tracked files missing from the folder and not marked for removal. */
    public String[] deleted() {
        return toArray(deleted);
    }

    /** Files in the folder that the repository does not track. */
    public String[] untracked() {
        return toArray(untracked);
    }

    public boolean isClean() {
        return staged.isEmpty() && modified.isEmpty() && deleted.isEmpty() && untracked.isEmpty();
    }

    /** True if switching versions now would lose or mix in changes. */
    public boolean hasUnrecordedChanges() {
        return !staged.isEmpty() || hasUnmarkedEdits();
    }

    /** True if some working files differ from what is recorded or marked. */
    public boolean hasUnmarkedEdits() {
        return !modified.isEmpty() || !deleted.isEmpty();
    }

    boolean isUntracked(String name) {
        return untrackedNames.contains(name);
    }

    private static String[] toArray(DynArray<String> list) {
        return list.toArray(new String[list.size()]);
    }
}

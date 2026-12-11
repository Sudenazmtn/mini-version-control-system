package minivcs.core;

import minivcs.ds.Stack;
import minivcs.ds.StringSet;

/**
 * Ancestor queries on the version graph (a DAG: a version can have several parents and several
 * children). Searches are depth-first with an explicit stack and a visited set, so every
 * version is expanded at most once.
 */
final class Ancestry {
    private Ancestry() {
    }

    /**
     * Is {@code ancestor} reachable from {@code descendant} by following parents? A version
     * counts as its own ancestor.
     *
     * <p>A version never descends from one with an equal or higher generation, so the search
     * skips every branch of the walk that has gone below the generation of {@code ancestor}.
     * Best case O(1) (same version, or the generations rule it out); worst case O(V + E).
     */
    static boolean isAncestor(ObjectStore store, String ancestor, String descendant) {
        if (ancestor.equals(descendant)) return true;
        int ancestorGeneration = store.requireCommit(ancestor).generation();
        StringSet visited = new StringSet();
        Stack<String> pending = new Stack<>();
        pending.push(descendant);
        while (!pending.isEmpty()) {
            String id = pending.pop();
            if (id.equals(ancestor)) return true;
            if (!visited.add(id)) continue;
            Commit commit = store.requireCommit(id);
            if (commit.generation() <= ancestorGeneration) continue;
            for (int i = 0; i < commit.parentCount(); i++) pending.push(commit.parent(i));
        }
        return false;
    }

    /** Every ancestor of {@code start}, including itself. O(V + E). */
    static StringSet ancestorsOf(ObjectStore store, String start) {
        StringSet visited = new StringSet();
        Stack<String> pending = new Stack<>();
        pending.push(start);
        while (!pending.isEmpty()) {
            String id = pending.pop();
            if (!visited.add(id)) continue;
            Commit commit = store.requireCommit(id);
            for (int i = 0; i < commit.parentCount(); i++) pending.push(commit.parent(i));
        }
        return visited;
    }

    /**
     * The closest version both {@code a} and {@code b} descend from: the common ancestor with
     * the highest generation, or null when the two histories are unrelated.
     *
     * <p>All ancestors of {@code a} go into a hash set; then the ancestors of {@code b} are
     * walked, without going past a common one, since its own ancestors cannot be closer.
     * O(V + E) time and O(V) space.
     */
    static String closestCommonAncestor(ObjectStore store, String a, String b) {
        StringSet ancestorsOfA = ancestorsOf(store, a);
        String best = null;
        int bestGeneration = -1;
        StringSet visited = new StringSet();
        Stack<String> pending = new Stack<>();
        pending.push(b);
        while (!pending.isEmpty()) {
            String id = pending.pop();
            if (!visited.add(id)) continue;
            Commit commit = store.requireCommit(id);
            if (ancestorsOfA.contains(id)) {
                if (commit.generation() > bestGeneration) {
                    best = id;
                    bestGeneration = commit.generation();
                }
                continue;
            }
            for (int i = 0; i < commit.parentCount(); i++) pending.push(commit.parent(i));
        }
        return best;
    }
}

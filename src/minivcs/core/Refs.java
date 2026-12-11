package minivcs.core;

import java.util.Objects;

import minivcs.ds.HashTable;

/**
 * The movable names of a repository: branches and HEAD.
 *
 * <p>A branch is only a name pointing at a commit, kept in a hash table (O(1) lookup), so two
 * branches created from the same version evolve independently. HEAD is either attached to a
 * branch (recording a version moves that branch) or detached at a specific commit (after
 * checking out an old version).
 */
final class Refs {
    static final String DEFAULT_BRANCH = "main";

    private final HashTable<String> tips;
    private String currentBranch;
    private String detachedAt;

    Refs() {
        this(new HashTable<String>(), DEFAULT_BRANCH, null);
    }

    Refs(HashTable<String> tips, String currentBranch, String detachedAt) {
        this.tips = tips;
        this.currentBranch = currentBranch;
        this.detachedAt = detachedAt;
    }

    /** The commit HEAD points at, or null on a branch that has no versions yet. */
    String headCommitId() {
        return currentBranch != null ? tips.get(currentBranch) : detachedAt;
    }

    /** The branch HEAD is attached to, or null when HEAD is detached. */
    String currentBranch() {
        return currentBranch;
    }

    String detachedAt() {
        return detachedAt;
    }

    boolean isDetached() {
        return currentBranch == null;
    }

    boolean hasBranch(String name) {
        return tips.containsKey(name);
    }

    String tipOf(String branch) {
        return tips.get(branch);
    }

    String[] branchNames() {
        return tips.sortedKeys();
    }

    void setTip(String branch, String commitId) {
        tips.put(branch, commitId);
    }

    void removeBranch(String branch) {
        tips.remove(branch);
    }

    void attach(String branch) {
        currentBranch = branch;
        detachedAt = null;
    }

    void detach(String commitId) {
        currentBranch = null;
        detachedAt = commitId;
    }

    void advanceCurrentBranch(String commitId) {
        if (currentBranch == null) throw new IllegalStateException("HEAD is detached");
        tips.put(currentBranch, commitId);
    }

    Refs copy() {
        return new Refs(tips.copy(), currentBranch, detachedAt);
    }

    boolean sameAs(Refs other) {
        return Objects.equals(currentBranch, other.currentBranch)
                && Objects.equals(detachedAt, other.detachedAt)
                && tips.sameEntriesAs(other.tips);
    }
}

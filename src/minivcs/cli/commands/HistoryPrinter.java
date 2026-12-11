package minivcs.cli.commands;

import java.io.PrintStream;
import java.text.SimpleDateFormat;
import java.util.Date;

import minivcs.core.Commit;
import minivcs.core.Repository;
import minivcs.ds.HashTable;

/** Prints history, either as a list or as a graph of all branches. */
final class HistoryPrinter {
    private static final String DATE_PATTERN = "yyyy-MM-dd HH:mm:ss";

    private HistoryPrinter() {
    }

    static void printList(PrintStream out, Commit[] commits) {
        SimpleDateFormat dates = new SimpleDateFormat(DATE_PATTERN);
        for (Commit commit : commits) {
            out.println("version " + commit.id());
            if (commit.isMerge())
                out.println("Merge:  " + Commit.shortId(commit.parent(0)) + " " + Commit.shortId(commit.parent(1)));
            out.println("Author: " + commit.author());
            out.println("Date:   " + dates.format(new Date(commit.timestamp())));
            out.println("    " + commit.message());
            out.println();
        }
    }

    /**
     * Every version of every branch, newest first. Branch names and HEAD are shown next to the
     * version they point at, "(fork)" marks a version more than one version was created from,
     * and a merge lists both parents, so divergence and reunion are visible.
     */
    static void printGraph(PrintStream out, Repository repo) {
        Commit[] commits = repo.allCommits();
        HashTable<String> labels = labelsByCommit(repo);
        HashTable<Integer> childCounts = childCounts(commits);
        for (int i = 0; i < commits.length; i++) {
            Commit commit = commits[i];
            StringBuilder line = new StringBuilder("* ").append(commit.shortId());
            String label = labels.get(commit.id());
            if (label != null) line.append(" (").append(label).append(')');
            Integer children = childCounts.get(commit.id());
            if (children != null && children > 1) line.append(" (fork)");
            line.append(' ').append(commit.message());
            out.println(line);
            if (commit.isMerge())
                out.println("|\\  merge of " + Commit.shortId(commit.parent(0)) + " and " + Commit.shortId(commit.parent(1)));
            else if (i < commits.length - 1)
                out.println("|");
        }
    }

    private static HashTable<String> labelsByCommit(Repository repo) {
        HashTable<String> labels = new HashTable<>();
        for (String branch : repo.branchNames()) addLabel(labels, repo.branchTip(branch), branch);
        if (repo.headCommitId() != null) addLabel(labels, repo.headCommitId(), "HEAD");
        return labels;
    }

    private static void addLabel(HashTable<String> labels, String commitId, String label) {
        String existing = labels.get(commitId);
        labels.put(commitId, existing == null ? label : existing + ", " + label);
    }

    private static HashTable<Integer> childCounts(Commit[] commits) {
        HashTable<Integer> counts = new HashTable<>();
        for (Commit commit : commits)
            for (int i = 0; i < commit.parentCount(); i++) {
                Integer count = counts.get(commit.parent(i));
                counts.put(commit.parent(i), count == null ? 1 : count + 1);
            }
        return counts;
    }
}

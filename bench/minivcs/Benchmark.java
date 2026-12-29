package minivcs;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Random;

import minivcs.core.ConflictResolver;
import minivcs.core.Repository;
import minivcs.diff.LineDiff;
import minivcs.ds.HashTable;

/**
 * Measures the critical operations with small, medium and large inputs and prints a table for the
 * design report. Every value is the median of several runs, after some runs that are not counted
 * (they let Java compile the hot code). Run with scripts/benchmark.sh or benchmark.bat.
 */
public final class Benchmark {
    private static final int[] SIZES = { 1000, 10000, 100000 };
    private static final int RUNS = 5;
    private static final int WARM_UP_RUNS = 3;
    private static final Random RANDOM = new Random(1);
    private static final String[] ROWS = {
        "Hash table search (one key)", "add (one file)", "status", "commit (one changed file)",
        "Undo of a commit", "Save the repository", "Load the repository", "log", "Ancestor check, 3 versions back",
        "Ancestor check, first version", "Closest common ancestor",
        "diff, 10 changed lines", "diff, 1% changed lines", "merge, one file, 2 changes",
    };
    private static final String[] INPUTS = {
        "keys", "tracked files", "tracked files", "tracked files", "tracked files", "tracked files",
        "tracked files", "versions", "versions", "versions", "versions", "lines", "lines", "lines",
    };

    /** Keeps results alive so that Java cannot skip the measured work. */
    private static long sink;

    private interface Action {
        void run() throws IOException;
    }

    private Benchmark() {
    }

    public static void main(String[] args) throws IOException {
        double[][] millis = new double[ROWS.length][SIZES.length];
        measure(1000, new double[ROWS.length][1], 0);   // warm-up of the whole program
        for (int s = 0; s < SIZES.length; s++) {
            System.err.println("measuring " + SIZES[s] + " ...");
            measure(SIZES[s], millis, s);
        }
        System.out.println("Java " + System.getProperty("java.version") + ", " + System.getProperty("os.name") + ", "
                + Runtime.getRuntime().availableProcessors() + " processors; median of " + RUNS + " runs, milliseconds");
        System.out.println();
        System.out.println("| Operation | Input size | 1,000 | 10,000 | 100,000 |");
        System.out.println("| --- | --- | --- | --- | --- |");
        for (int r = 0; r < ROWS.length; r++) {
            StringBuilder line = new StringBuilder("| " + ROWS[r] + " | " + INPUTS[r] + " |");
            for (double value : millis[r]) line.append(' ').append(format(value)).append(" |");
            System.out.println(line);
        }
    }

    private static void measure(int n, double[][] out, int column) throws IOException {
        int row = 0;
        out[row++][column] = hashTable(n);
        row = files(n, out, column, row);
        row = versions(n, out, column, row);
        lines(n, out, column, row);
    }

    private static double hashTable(int n) {
        HashTable<Integer> table = new HashTable<>();
        String[] keys = new String[n];
        for (int i = 0; i < n; i++) {
            keys[i] = "folder/file" + i + ".txt";
            table.put(keys[i], i);
        }
        int searches = 1000000;
        try {
            return median(() -> { }, () -> {
                int k = 0;
                for (int i = 0; i < searches; i++) {
                    k = (k + 7919) % n;
                    sink += table.get(keys[k]);
                }
            }) / searches;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** One repository with n small files, 100 in each folder. */
    private static int files(int n, double[][] out, int column, int row) throws IOException {
        File dir = Files.createTempDirectory("minivcs-bench").toFile();
        for (int i = 0; i < n; i++) write(dir, fileName(i), "file " + i + "\nsecond line\n");
        Repository.init(dir);
        Repository repo = Repository.open(dir);
        repo.add(".");
        repo.commit("all files", "bench");
        String changed = fileName(n / 2);
        int[] edit = new int[1];
        Action editFile = () -> write(dir, changed, "edit " + edit[0]++ + "\n");
        Action editAndAdd = () -> {
            editFile.run();
            repo.add(changed);
        };

        out[row++][column] = median(editFile, () -> repo.add(changed));
        out[row++][column] = median(() -> { }, () -> sink += repo.status().staged().length);
        out[row++][column] = median(editAndAdd, () -> repo.commit("edit", "bench"));
        out[row++][column] = median(() -> {
            editAndAdd.run();
            repo.commit("edit", "bench");
        }, () -> repo.undo());
        out[row++][column] = median(() -> { }, repo::save);
        out[row++][column] = median(() -> { }, () -> sink += Repository.open(dir).branchNames().length);
        deleteAll(dir);
        return row;
    }

    /** One repository with n versions: a common part, then two branches of n / 4 versions each. */
    private static int versions(int n, double[][] out, int column, int row) throws IOException {
        File dir = Files.createTempDirectory("minivcs-bench").toFile();
        Repository.init(dir);
        Repository repo = Repository.open(dir);
        String first = record(repo, dir, 0);
        for (int i = 1; i < n / 2; i++) record(repo, dir, i);
        repo.createBranch("other");
        for (int i = 0; i < n / 4; i++) record(repo, dir, n + i);
        repo.checkout("other");
        String[] last = new String[4];
        for (int i = 0; i < n / 4; i++) last[i % 4] = record(repo, dir, 2 * n + i);
        String threeBack = last[(n / 4) % 4];

        out[row++][column] = median(() -> { }, () -> sink += repo.history(null).length);
        int repeat = 1000;
        out[row++][column] = median(() -> { }, () -> {
            for (int i = 0; i < repeat; i++) sink += repo.isAncestor(threeBack, "other") ? 1 : 0;
        }) / repeat;
        out[row++][column] = median(() -> { }, () -> sink += repo.isAncestor(first, "other") ? 1 : 0);
        out[row++][column] = median(() -> { }, () -> sink += repo.closestCommonAncestor("main", "other").length());
        deleteAll(dir);
        return row;
    }

    private static void lines(int n, double[][] out, int column, int row) throws IOException {
        String oldText = text(n, 0);
        String tenChanged = text(n, 10);
        String onePercent = text(n, n / 100);
        out[row++][column] = median(() -> { }, () -> sink += LineDiff.compare(oldText, tenChanged).length);
        out[row++][column] = median(() -> { }, () -> sink += LineDiff.compare(oldText, onePercent).length);

        File dir = Files.createTempDirectory("minivcs-bench").toFile();
        Repository.init(dir);
        Repository repo = Repository.open(dir);
        saveVersion(repo, dir, oldText);
        repo.createBranch("other");
        saveVersion(repo, dir, "ours\n" + oldText);
        repo.checkout("other");
        saveVersion(repo, dir, oldText + "theirs\n");
        repo.checkout("main");
        boolean[] merged = new boolean[1];
        ConflictResolver none = (name, ours, theirs, branch) -> ConflictResolver.Choice.ABORT;
        out[row][column] = median(() -> {
            if (merged[0]) repo.undo();
        }, () -> {
            repo.merge("other", "bench", none);
            merged[0] = true;
        });
        deleteAll(dir);
    }

    // ----------------------------------------------------------------------------- helpers

    private static double median(Action prepare, Action action) throws IOException {
        double[] times = new double[RUNS];
        for (int run = -WARM_UP_RUNS; run < RUNS; run++) {
            prepare.run();
            long start = System.nanoTime();
            action.run();
            double time = (System.nanoTime() - start) / 1e6;
            if (run < 0) continue;
            int i = run;
            for (; i > 0 && times[i - 1] > time; i--) times[i] = times[i - 1];
            times[i] = time;
        }
        return times[RUNS / 2];
    }

    private static String text(int lines, int changes) {
        boolean[] changed = new boolean[lines];
        for (int i = 0; i < changes; ) {
            int line = RANDOM.nextInt(lines);
            if (changed[line]) continue;
            changed[line] = true;
            i++;
        }
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < lines; i++) text.append(changed[i] ? "changed " : "line ").append(i).append('\n');
        return text.toString();
    }

    private static void saveVersion(Repository repo, File dir, String content) throws IOException {
        write(dir, "f.txt", content);
        repo.add("f.txt");
        repo.commit("version", "bench");
    }

    private static String record(Repository repo, File dir, int number) throws IOException {
        saveVersion(repo, dir, number + "\n");
        return repo.headCommitId();
    }

    private static String fileName(int i) {
        return "folder" + i / 100 + "/file" + i + ".txt";
    }

    private static void write(File dir, String name, String content) throws IOException {
        File file = new File(dir, name);
        file.getParentFile().mkdirs();
        Files.write(file.toPath(), content.getBytes(StandardCharsets.UTF_8));
    }

    private static void deleteAll(File file) {
        File[] content = file.listFiles();
        if (content != null) for (File child : content) deleteAll(child);
        file.delete();
    }

    private static String format(double millis) {
        if (millis >= 100) return String.format(java.util.Locale.US, "%.0f", millis);
        if (millis >= 1) return String.format(java.util.Locale.US, "%.1f", millis);
        return String.format(java.util.Locale.US, millis >= 0.001 ? "%.4f" : "%.6f", millis);
    }
}

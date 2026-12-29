package minivcs;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Random;

import minivcs.core.BlameLine;
import minivcs.core.Commit;
import minivcs.core.ConflictResolver;
import minivcs.core.HistoryFilter;
import minivcs.core.MergeResult;
import minivcs.core.Repository;
import minivcs.core.VcsException;
import minivcs.diff.DiffLine;
import minivcs.diff.LineDiff;
import minivcs.diff.Merge3;
import minivcs.ds.DynArray;
import minivcs.ds.HashTable;
import minivcs.ds.Sorter;
import minivcs.util.Sha1;

/**
 * Tests without any library. Run with scripts/test.sh or test.bat; exit code 1 means a failure.
 * Random tests always use the same seed, so a failure can be repeated.
 */
public final class SelfTest {
    private static final Random RANDOM = new Random(42);
    private static int checks;

    private interface Action {
        void run() throws IOException;
    }

    public static void main(String[] args) throws IOException {
        test("sha1", SelfTest::sha1);
        test("hash table", SelfTest::hashTable);
        test("sorter", SelfTest::sorter);
        test("diff is correct and as small as possible", SelfTest::diffIsMinimal);
        test("diff of large files", SelfTest::diffLarge);
        test("line merge", SelfTest::lineMerge);
        test("merge in a repository", SelfTest::repositoryMerge);
        test("aborted merge changes nothing", SelfTest::abortedMerge);
        test("folders", SelfTest::folders);
        test("untracked files are never overwritten", SelfTest::untrackedIsSafe);
        test("blame", SelfTest::blame);
        test("history filters", SelfTest::historyFilters);
        test("random operations, undo and redo", SelfTest::randomUndoRedo);
        test("saved state can be loaded in another folder", SelfTest::initFrom);
        System.out.println("All tests passed (" + checks + " checks).");
    }

    private static void test(String name, Action action) throws IOException {
        action.run();
        System.out.println("ok  " + name);
    }

    // -------------------------------------------------------------------------- structures

    private static void sha1() {
        equal("a9993e364706816aba3e25717850c26c9cd0d89d", Sha1.hash("abc"));
        equal("da39a3ee5e6b4b0d3255bfef95601890afd80709", Sha1.hash(""));
    }

    private static void hashTable() {
        HashTable<Integer> table = new HashTable<>();
        int[] expected = new int[500];
        for (int step = 0; step < 20000; step++) {
            int key = RANDOM.nextInt(expected.length);
            if (RANDOM.nextInt(3) == 0) {
                Integer removed = table.remove("k" + key);
                equal(expected[key], removed == null ? 0 : removed);
                expected[key] = 0;
            } else {
                expected[key] = step + 1;
                table.put("k" + key, step + 1);
            }
        }
        int size = 0;
        for (int i = 0; i < expected.length; i++) {
            Integer value = table.get("k" + i);
            equal(expected[i], value == null ? 0 : value);
            if (expected[i] != 0) size++;
        }
        equal(size, table.size());
        table.put("Aa", -1);
        table.put("BB", -2);   // same hash as "Aa"
        equal(-1, table.get("Aa"));
        equal(-2, table.get("BB"));
    }

    private static void sorter() {
        for (int n = 0; n < 60; n++) {
            String[] items = new String[n];
            for (int i = 0; i < n; i++) items[i] = String.valueOf(RANDOM.nextInt(50));
            Sorter.sort(items);
            for (int i = 1; i < n; i++) check(items[i - 1].compareTo(items[i]) <= 0, "sorted");
        }
    }

    // -------------------------------------------------------------------------------- diff

    private static void diffIsMinimal() {
        for (int round = 0; round < 60000; round++) {
            int letters = 1 + RANDOM.nextInt(6);
            String a = randomText(RANDOM.nextInt(14), letters);
            String b = randomText(RANDOM.nextInt(14), letters);
            StringBuilder oldText = new StringBuilder();
            StringBuilder newText = new StringBuilder();
            int unchanged = 0;
            for (DiffLine line : LineDiff.compare(a, b)) {
                if (line.kind() != DiffLine.Kind.ADDED) oldText.append(line.text());
                if (line.kind() != DiffLine.Kind.REMOVED) newText.append(line.text());
                if (line.kind() == DiffLine.Kind.UNCHANGED) unchanged++;
            }
            equal(a, oldText.toString());
            equal(b, newText.toString());
            equal(longestCommonSubsequence(a, b), unchanged);
        }
    }

    private static void diffLarge() {
        StringBuilder a = new StringBuilder();
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 100000; i++) {
            a.append("line ").append(i).append('\n');
            b.append(i % 1000 == 0 ? "changed " : "line ").append(i).append('\n');
        }
        int changed = 0;
        for (DiffLine line : LineDiff.compare(a.toString(), b.toString()))
            if (line.kind() != DiffLine.Kind.UNCHANGED) changed++;
        equal(200, changed);
    }

    /** The textbook table, as an independent check of the faster algorithm. */
    private static int longestCommonSubsequence(String a, String b) {
        String[] x = a.isEmpty() ? new String[0] : a.split("(?<=\n)");
        String[] y = b.isEmpty() ? new String[0] : b.split("(?<=\n)");
        int[][] best = new int[x.length + 1][y.length + 1];
        for (int i = 1; i <= x.length; i++)
            for (int j = 1; j <= y.length; j++)
                best[i][j] = x[i - 1].equals(y[j - 1]) ? best[i - 1][j - 1] + 1
                        : Math.max(best[i - 1][j], best[i][j - 1]);
        return best[x.length][y.length];
    }

    private static String randomText(int lines, int letters) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < lines; i++) {
            text.append((char) ('a' + RANDOM.nextInt(letters)));
            if (i < lines - 1 || RANDOM.nextBoolean()) text.append('\n');
        }
        return text.toString();
    }

    // ------------------------------------------------------------------------------- merge

    private static void lineMerge() {
        Merge3.ConflictChooser never = (ours, theirs) -> {
            throw new AssertionError("unexpected conflict");
        };
        equal("A\nb\nc\nd\nE\n", Merge3.merge("a\nb\nc\nd\ne\n", "A\nb\nc\nd\ne\n", "a\nb\nc\nd\nE\n", never));
        equal("b\nc\nx\n", Merge3.merge("a\nb\nc\n", "b\nc\n", "a\nb\nc\nx\n", never));
        equal("same\nb\n", Merge3.merge("a\nb\n", "same\nb\n", "same\nb\n", never));
        String[] seen = new String[1];
        equal("1\ntheirs\n3\n4\nour end\n", Merge3.merge("1\n2\n3\n4\n5\n", "1\nours\n3\n4\nour end\n",
                "1\ntheirs\n3\n4\n5\n", (ours, theirs) -> {
                    seen[0] = ours + "|" + theirs;
                    return theirs;
                }));
        equal("ours\n|theirs\n", seen[0]);
        for (int round = 0; round < 20000; round++) {
            String base = randomText(RANDOM.nextInt(10), 5);
            String side = randomText(RANDOM.nextInt(10), 5);
            equal(side, Merge3.merge(base, side, base, never));
            equal(side, Merge3.merge(base, base, side, never));
            equal(side, Merge3.merge(base, side, side, never));
            String other = randomText(RANDOM.nextInt(10), 5);
            Merge3.merge(base, side, other, (ours, theirs) -> {
                check(!ours.equals(theirs), "a conflict has two different sides");
                return ours;
            });
        }
    }

    private static void repositoryMerge() throws IOException {
        File dir = newFolder();
        Repository repo = newRepository(dir);
        commit(repo, dir, "f.txt", "1\n2\n3\n4\n5\n", "base", "Ann");
        repo.createBranch("other");
        commit(repo, dir, "f.txt", "ONE\n2\n3\n4\n5\n", "first line", "Ann");
        repo.checkout("other");
        commit(repo, dir, "f.txt", "1\n2\n3\n4\nFIVE\n", "last line", "Bob");
        repo.checkout("main");
        MergeResult result = repo.merge("other", "Ann", noQuestions());
        equal(MergeResult.Kind.MERGED, result.kind());
        equal(0, result.conflictsResolved());
        equal("ONE\n2\n3\n4\nFIVE\n", read(dir, "f.txt"));
        equal(2, repo.findCommit(result.commitId()).parentCount());
        check(repo.isAncestor("other", "main"), "other is an ancestor of main");
        repo.undo();
        equal("ONE\n2\n3\n4\n5\n", read(dir, "f.txt"));
        repo.redo();
        equal("ONE\n2\n3\n4\nFIVE\n", read(dir, "f.txt"));
        repo.save();
        equal(result.commitId(), Repository.open(dir).headCommitId());
    }

    private static void abortedMerge() throws IOException {
        File dir = newFolder();
        Repository repo = newRepository(dir);
        commit(repo, dir, "f.txt", "1\n2\n3\n", "base", "Ann");
        repo.createBranch("other");
        commit(repo, dir, "f.txt", "x\n2\nx\n", "ours", "Ann");
        repo.checkout("other");
        commit(repo, dir, "f.txt", "y\n2\ny\n", "theirs", "Bob");
        repo.checkout("main");
        repo.save();
        String before = read(dir, ".minivcs/state.txt");
        int[] asked = new int[1];
        fails(() -> repo.merge("other", "Ann", (name, ours, theirs, branch) ->
                ++asked[0] == 1 ? ConflictResolver.Choice.THEIRS : ConflictResolver.Choice.ABORT));
        equal(2, asked[0]);
        repo.save();
        equal(before.length(), read(dir, ".minivcs/state.txt").length());
        equal("x\n2\nx\n", read(dir, "f.txt"));
    }

    // ------------------------------------------------------------------------- repository

    private static void folders() throws IOException {
        File dir = newFolder();
        Repository repo = newRepository(dir);
        write(dir, "src/app/Main.txt", "main\n");
        write(dir, "src/readme.txt", "hi\n");
        write(dir, ".hidden/x.txt", "no\n");
        equal(2, repo.status().untracked().length);
        equal(2, repo.add("src").length);
        repo.commit("with folders", "Ann");
        String first = repo.headCommitId();
        delete(dir, "src/app/Main.txt");
        equal(1, repo.add("src/app").length);
        repo.commit("remove main", "Ann");
        repo.checkout(first);
        equal("main\n", read(dir, "src/app/Main.txt"));
        repo.checkout("main");
        check(!new File(dir, "src/app").exists(), "the empty folder is gone");

        // src/readme.txt becomes a folder in the next version
        delete(dir, "src/readme.txt");
        write(dir, "src/readme.txt/a.txt", "a\n");
        repo.add("src/readme.txt/a.txt");
        fails(() -> repo.commit("clash", "Ann"));
        repo.add("src/readme.txt");
        repo.commit("file to folder", "Ann");
        repo.checkout(first);
        equal("hi\n", read(dir, "src/readme.txt"));
        repo.checkout("main");
        equal("a\n", read(dir, "src/readme.txt/a.txt"));
        for (String bad : new String[] { "../x", "/x", "a//b", ".git/x", "a/../../x", "" })
            fails(() -> repo.add(bad));
    }

    private static void untrackedIsSafe() throws IOException {
        for (String mine : new String[] { "d/f.txt", "d", "d/f.txt/deep" }) {
            File dir = newFolder();
            Repository repo = newRepository(dir);
            commit(repo, dir, "a.txt", "1\n", "one", "Ann");
            repo.createBranch("empty");
            commit(repo, dir, "d/f.txt", "tracked\n", "two", "Ann");
            repo.checkout("empty");
            write(dir, mine, "mine\n");
            write(dir, "a.txt", "1\n");
            fails(() -> repo.checkout("main"));
            fails(() -> repo.merge("main", "Ann", noQuestions()));
            equal("mine\n", read(dir, mine));
            equal("empty", repo.currentBranch());
        }
    }

    private static void blame() throws IOException {
        File dir = newFolder();
        Repository repo = newRepository(dir);
        commit(repo, dir, "f.txt", "a\nb\nc\n", "v1", "Ann");
        repo.createBranch("other");
        commit(repo, dir, "f.txt", "a\nb\nc\nd\n", "v2", "Bob");
        repo.checkout("other");
        commit(repo, dir, "f.txt", "top\na\nb\nc\n", "v3", "Cem");
        repo.checkout("main");
        repo.merge("other", "Ann", noQuestions());
        commit(repo, dir, "g.txt", "g\n", "v5", "Dan");
        String authors = "";
        for (BlameLine line : repo.blame(null, "f.txt")) authors += line.commit().author() + " ";
        equal("Cem Ann Ann Ann Bob ", authors);
        fails(() -> repo.blame(null, "none.txt"));
    }

    private static void historyFilters() throws IOException {
        File dir = newFolder();
        Repository repo = newRepository(dir);
        commit(repo, dir, "a.txt", "1\n", "v1", "Ann");
        commit(repo, dir, "b.txt", "1\n", "v2", "Bob");
        commit(repo, dir, "a.txt", "2\n", "v3", "Bob");
        equal("v3 v2 ", messages(repo.history(null, new HistoryFilter().byAuthor("bob"))));
        equal("v3 v1 ", messages(repo.history(null, new HistoryFilter().touching("a.txt"))));
        equal("v3 ", messages(repo.history(null, new HistoryFilter().touching("a.txt").byAuthor("Bob"))));
        repo.createBranch("other");
        commit(repo, dir, "a.txt", "3\n", "v4", "Ann");
        repo.checkout("other");
        commit(repo, dir, "b.txt", "2\n", "v4b", "Cem");
        repo.checkout("main");
        repo.merge("other", "Ann", noQuestions());
        equal("v4b ", messages(repo.history(null, new HistoryFilter().byAuthor("Cem"))));
        equal(6, repo.history(null).length);
        long tomorrow = System.currentTimeMillis() + 86400000L;
        equal("", messages(repo.history(null, new HistoryFilter().from(tomorrow))));
        equal(6, repo.history(null, new HistoryFilter().before(tomorrow)).length);
    }

    /** Does random operations, then undoes all of them and redoes all of them, comparing every state. */
    private static void randomUndoRedo() throws IOException {
        for (int round = 0; round < 25; round++) {
            File dir = newFolder();
            Repository repo = newRepository(dir);
            commit(repo, dir, "f0.txt", "0\n", "start", "Ann");
            DynArray<String> states = new DynArray<>();
            states.add(describe(repo));
            for (int step = 0; step < 40; step++) {
                String before = describe(repo);
                try {
                    randomOperation(repo, dir, step, states);
                } catch (VcsException expected) {
                    equal(before, describe(repo));
                }
                if (!describe(repo).equals(before)) states.add(describe(repo));
                if (step % 10 == 9) {
                    repo.save();
                    repo = Repository.open(dir);
                }
            }
            for (int i = states.size() - 2; i >= 0; i--) {
                check(repo.undo(), "can undo");
                equal(states.get(i), describe(repo));
                discardEdits(repo, dir);
            }
            for (int i = 1; i < states.size(); i++) {
                check(repo.redo(), "can redo");
                equal(states.get(i), describe(repo));
                discardEdits(repo, dir);
            }
            check(!repo.redo(), "nothing left to redo");
            check(!repo.status().hasUnmarkedEdits(), "the files match the state");
        }
    }

    private static void randomOperation(Repository repo, File dir, int step, DynArray<String> states)
            throws IOException {
        String[] branches = repo.branchNames();
        String branch = branches[RANDOM.nextInt(branches.length)];
        switch (RANDOM.nextInt(6)) {
            case 0:
                repo.createBranch("b" + step);
                break;
            case 1:
                repo.checkout(branch);
                break;
            case 2:
                repo.merge(branch, "Ann", (n, o, t, b) -> ConflictResolver.Choice.values()[RANDOM.nextInt(3)]);
                break;
            case 3:
                repo.deleteBranch(branch);
                break;
            default:
                if (repo.isDetached()) return;
                String name = "f" + RANDOM.nextInt(4) + ".txt";
                write(dir, name, randomText(1 + RANDOM.nextInt(6), 4) + step);
                repo.add(name);
                states.add(describe(repo));
                repo.commit("step " + step, "Ann");
        }
    }

    /**
     * Undoing "add" keeps the user's edit in the file, and the program then refuses to overwrite it.
     * This does what the user would do: bring the files back to the last version.
     */
    private static void discardEdits(Repository repo, File dir) throws IOException {
        if (repo.status().staged().length > 0) return;
        for (String name : repo.status().modified()) write(dir, name, repo.getFileAtVersion(null, name));
        for (String name : repo.status().deleted()) write(dir, name, repo.getFileAtVersion(null, name));
        for (String name : repo.status().untracked()) delete(dir, name);
    }

    private static String describe(Repository repo) {
        StringBuilder text = new StringBuilder();
        text.append(repo.currentBranch()).append(' ').append(repo.headCommitId());
        for (String b : repo.branchNames()) text.append(' ').append(b).append('=').append(repo.branchTip(b));
        for (String s : repo.status().staged()) text.append(" +").append(s);
        return text.toString();
    }

    private static void initFrom() throws IOException {
        File dir = newFolder();
        Repository repo = newRepository(dir);
        commit(repo, dir, "x/a.txt", "1\n", "v1", "Ann");
        repo.save();
        File copy = newFolder();
        check(Repository.initFrom(copy, new File(dir, ".minivcs/state.txt")), "loaded");
        equal("1\n", read(copy, "x/a.txt"));
        check(Repository.open(copy).status().isClean(), "clean");
        File busy = newFolder();
        write(busy, "x/a.txt", "mine\n");
        fails(() -> Repository.initFrom(busy, new File(dir, ".minivcs/state.txt")));
        equal("mine\n", read(busy, "x/a.txt"));
    }

    // ----------------------------------------------------------------------------- helpers

    private static Repository newRepository(File dir) {
        check(Repository.init(dir), "new repository");
        return Repository.open(dir);
    }

    private static Commit commit(Repository repo, File dir, String name, String content, String message, String author)
            throws IOException {
        write(dir, name, content);
        repo.add(name);
        return repo.commit(message, author);
    }

    private static ConflictResolver noQuestions() {
        return (name, ours, theirs, branch) -> {
            throw new AssertionError("unexpected conflict in " + name);
        };
    }

    private static String messages(Commit[] commits) {
        StringBuilder text = new StringBuilder();
        for (Commit commit : commits) text.append(commit.message()).append(' ');
        return text.toString();
    }

    private static File newFolder() throws IOException {
        return Files.createTempDirectory("minivcs-test").toFile();
    }

    private static void write(File dir, String name, String content) throws IOException {
        File file = new File(dir, name);
        file.getParentFile().mkdirs();
        Files.write(file.toPath(), content.getBytes(StandardCharsets.UTF_8));
    }

    private static String read(File dir, String name) throws IOException {
        return new String(Files.readAllBytes(new File(dir, name).toPath()), StandardCharsets.UTF_8);
    }

    private static void delete(File dir, String name) throws IOException {
        Files.delete(new File(dir, name).toPath());
    }

    private static void fails(Runnable action) {
        try {
            action.run();
        } catch (VcsException expected) {
            checks++;
            return;
        }
        throw new AssertionError("expected an error");
    }

    private static void equal(Object expected, Object actual) {
        checks++;
        if (!expected.equals(actual)) throw new AssertionError("expected <" + expected + "> but got <" + actual + ">");
    }

    private static void check(boolean condition, String what) {
        checks++;
        if (!condition) throw new AssertionError("failed: " + what);
    }
}

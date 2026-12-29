package minivcs.core;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import minivcs.ds.DynArray;
import minivcs.ds.Sorter;

/**
 * The working area: the real files in the repository folder. All disk access to the user's
 * files goes through this class. Hidden files (starting with '.') are never tracked, which
 * also keeps the repository's own {@code .minivcs} folder out of the way.
 */
final class Workspace {
    private final File root;

    Workspace(File root) {
        this.root = root;
    }

    File metadataDirectory() {
        return new File(root, Repository.METADATA_DIR);
    }

    /**
     * Files are named by their path from the repository folder, with '/' between folders. Hidden
     * names and paths that leave the folder (such as "../x" or "/x") are refused.
     */
    static void requireTrackableName(String name) {
        for (String part : name.split("/", -1))
            if (part.isEmpty() || part.startsWith(".") || part.indexOf('\\') >= 0)
                throw new VcsException("Cannot track '" + name
                        + "': only visible files inside the repository folder can be tracked.");
    }

    boolean exists(String name) {
        return file(name).isFile();
    }

    String read(String name) {
        try {
            return new String(Files.readAllBytes(file(name).toPath()), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("cannot read " + name, e);
        }
    }

    void write(String name, String content) {
        try {
            File parent = file(name).getParentFile();
            if (!parent.isDirectory() && !parent.mkdirs()) throw new IOException("cannot create folder " + parent);
            Files.write(file(name).toPath(), content.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException("cannot write " + name, e);
        }
    }

    /** Deletes a file, and the folders that become empty because of it. */
    void delete(String name) {
        File file = file(name);
        if (file.exists() && !file.delete())
            throw new UncheckedIOException("cannot delete " + name, new IOException(file.getPath()));
        String folder = parentOf(name);
        while (folder != null && isEmptyDirectory(file(folder)) && file(folder).delete()) folder = parentOf(folder);
    }

    /** "a/b/c.txt" gives "a/b"; a name without a folder gives null. */
    static String parentOf(String name) {
        int slash = name.lastIndexOf('/');
        return slash < 0 ? null : name.substring(0, slash);
    }

    private static boolean isEmptyDirectory(File directory) {
        String[] content = directory.list();
        return content != null && content.length == 0;
    }

    /** Visible regular files in the folder and all its subfolders, alphabetically. */
    String[] fileNames() {
        return filesUnder("");
    }

    /** Visible files inside {@code directory}, or null if there is no such directory. */
    String[] fileNamesIn(String directory) {
        return file(directory).isDirectory() ? filesUnder(directory + "/") : null;
    }

    private String[] filesUnder(String prefix) {
        DynArray<String> found = new DynArray<>();
        collect(prefix, found);
        String[] names = found.toArray(new String[found.size()]);
        Sorter.sort(names);
        return names;
    }

    private void collect(String prefix, DynArray<String> found) {
        String[] entries = file(prefix).list();
        if (entries == null) return;
        for (String entry : entries) {
            if (entry.startsWith(".")) continue;
            File file = file(prefix + entry);
            if (file.isFile()) found.add(prefix + entry);
            else if (file.isDirectory() && !Files.isSymbolicLink(file.toPath())) collect(prefix + entry + "/", found);
        }
    }

    private File file(String name) {
        return new File(root, name);
    }
}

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

    /** Only visible files directly in the repository folder can be tracked. */
    static void requireTrackableName(String name) {
        if (name.isEmpty() || name.startsWith(".") || name.indexOf('/') >= 0 || name.indexOf('\\') >= 0)
            throw new VcsException("Cannot track '" + name
                    + "': only visible files directly in the repository folder can be tracked.");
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
            Files.write(file(name).toPath(), content.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException("cannot write " + name, e);
        }
    }

    void delete(String name) {
        File file = file(name);
        if (file.exists() && !file.delete())
            throw new UncheckedIOException("cannot delete " + name, new IOException(file.getPath()));
    }

    /** Visible regular files in the folder, alphabetically. */
    String[] fileNames() {
        String[] all = root.list();
        DynArray<String> visible = new DynArray<>();
        if (all != null)
            for (String name : all)
                if (!name.startsWith(".") && file(name).isFile()) visible.add(name);
        String[] names = visible.toArray(new String[visible.size()]);
        Sorter.sort(names);
        return names;
    }

    private File file(String name) {
        return new File(root, name);
    }
}

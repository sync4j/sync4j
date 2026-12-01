package com.fathzer.sync4j.file;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;

import com.fathzer.sync4j.Entry;
import com.fathzer.sync4j.HashAlgorithm;
import com.fathzer.sync4j.helper.AbstractFileProvider;

/**
 * A local file provider.
 */
public class LocalProvider extends AbstractFileProvider {
    @Override
    public boolean isStronglyConsistent() {
        return true;
    }

    private static final String CREATION_TIME = "creationTime";
    private static final long CREATION_TIME_PRECISION;

    final Path rootPath;

    static {
        try {
            // Safe: createTempFile creates a new file, only accessible to its owner on POSIX systems
            Path path = Files.createTempFile("sync4j", "test"); // NOSONAR
            try {
                FileTime creationTime = FileTime.fromMillis(123456789);
                Files.setAttribute(path, CREATION_TIME, creationTime);
                boolean isCreationTimeImmutable = !Files.getAttribute(path, CREATION_TIME).equals(creationTime);
                CREATION_TIME_PRECISION = isCreationTimeImmutable?Long.MAX_VALUE:0;
            } finally {
                Files.delete(path);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Constructor.
     * @param rootPath the path of the folder that will be the root of the provider.
     */
    public LocalProvider(Path rootPath) {
        super(true, List.of(HashAlgorithm.values()), false);
        // Normalized, so that the paths of the entries can be compared with it (see resolve)
        this.rootPath = rootPath.toAbsolutePath().normalize();
        if (!Files.isDirectory(this.rootPath)) {
            throw new IllegalArgumentException("Root path (" + rootPath + ") must be a directory");
        }
    }

    @Override
    public long getCreationTimePrecision() {
        return CREATION_TIME_PRECISION;
    }

    @Override
    public Entry get(String path) throws IOException {
        this.checkPath(path);
        if (path.startsWith("/")) {
            path = path.substring(1);
        }
        return new LocalFile(resolve(rootPath, path), this);
    }

    /**
     * Resolves a path against a folder of the provider, and checks that the result is under the root of the provider.
     * <br>The names are checked before (see {@link #checkPath(String)} and {@link com.fathzer.sync4j.Folder#checkFileName(String)}), but the file system
     * can have other ways to go out of a folder (for instance <code>C:</code> or <code>\..</code> on Windows): the result is checked too.
     * @param folder a folder of the provider
     * @param relative the relative path
     * @return the normalized path
     * @throws IllegalArgumentException if the path is not under the root of the provider
     */
    Path resolve(Path folder, String relative) {
        final Path result = folder.resolve(relative).normalize();
        if (!result.startsWith(rootPath)) {
            throw new IllegalArgumentException("Path (" + relative + ") is not under the root of the provider");
        }
        return result;
    }

    void checkWriteable() throws IOException {
        super.checkReadOnly();
    }
}

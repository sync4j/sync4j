package com.fathzer.sync4j.file;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.Objects;
import java.util.function.LongConsumer;
import java.util.stream.Stream;

import com.fathzer.sync4j.Entry;
import com.fathzer.sync4j.File;
import com.fathzer.sync4j.FileProvider;
import com.fathzer.sync4j.Folder;
import com.fathzer.sync4j.HashAlgorithm;
import com.fathzer.sync4j.util.ProgressInputStream;

/**
 * A local file.
 */
class LocalFile implements File, Folder {
    private static final String CREATION_TIME = "creationTime";
	private final Path path;
    private final LocalProvider provider;

    /**
     * Constructor.
     * @param path the path of the file
     */
    LocalFile(Path path, LocalProvider provider) {
        this.path = path.toAbsolutePath();
        this.provider = provider;
    }

    private boolean isRoot() {
        return path.equals(provider.rootPath);
    }

    @Override
    public FileProvider getFileProvider() {
        return provider;
    }

    @Override
    public boolean isFile() {
        return Files.isRegularFile(path);
    }

    @Override
    public boolean exists() {
        return Files.exists(path);
    }

    @Override
    public boolean isFolder() {
        return Files.isDirectory(path);
    }

    @Override
    public Folder getParent() {
        if (isRoot()) {
            return null;
        }
        return new LocalFile(path.getParent(), provider);
    }

    @Override
    public String getName() {
        return isRoot() ? "" : path.getFileName().toString();
    }

    @Override
    public long getSize() throws IOException {
        return Files.size(path);
    }

    @Override
    public long getCreationTime() throws IOException {
        final FileTime attribute = (FileTime) Files.getAttribute(path, CREATION_TIME);
        return attribute.toMillis();
    }

    @Override
    public long getLastModifiedTime() throws IOException {
        return Files.getLastModifiedTime(path).toMillis();
    }

    @Override
    public String getHash(HashAlgorithm hashAlgorithm) throws IOException {
        return hashAlgorithm.computeHash(path);
    }

    @Override
    public List<Entry> list() throws IOException {
        try (Stream<Path> stream = Files.list(path)) {
            return stream.map(p -> (Entry) new LocalFile(p, provider)).toList();
        }
    }

    @Override
    public void delete() throws IOException {
        provider.checkWriteable();
        if (isFolder()) {
            if (isRoot()) {
                throw new IOException("Cannot delete root folder");
            }
            deletedFolder(path);
        } else if (exists()) {
            Files.delete(path);
        }
    }

    private void deletedFolder(Path pathToBeDeleted) throws IOException {
        Files.walkFileTree(pathToBeDeleted, new SimpleFileVisitor<Path>() {
            @Override
            public FileVisitResult postVisitDirectory(Path dir, IOException exc) throws IOException {
                if (exc != null) {
                    throw exc;
                }
                Files.delete(dir);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Files.delete(file);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    @Override
    public InputStream getInputStream() throws IOException {
        return Files.newInputStream(path);
    }

    @Override
    public File copy(String fileName, File content, LongConsumer progressListener) throws IOException {
        provider.checkWriteable();
        checkFileName(fileName);
        Objects.requireNonNull(content, "Content cannot be null");

        final Path targetPath = provider.resolve(path, fileName);

        try (InputStream in = progressListener != null
                ? new ProgressInputStream(content.getInputStream(), progressListener)
                : content.getInputStream()) {
            Files.copy(in, targetPath, StandardCopyOption.REPLACE_EXISTING);
        }

        // Copy file attributes
        Files.setLastModifiedTime(targetPath, FileTime.fromMillis(content.getLastModifiedTime()));

        // Note: Setting creation time is platform dependent and may not work on all systems
        try {
            Files.setAttribute(targetPath, CREATION_TIME, FileTime.fromMillis(content.getCreationTime()));
        } catch (UnsupportedOperationException | IOException e) {
            // Ignore if setting creation time is not supported
        }
        return new LocalFile(targetPath, provider);
    }

    @Override
    public Folder mkdir(String folderName) throws IOException {
        provider.checkWriteable();
        checkFileName(folderName);
        final Path targetPath = provider.resolve(path, folderName);
        try {
            Files.createDirectory(targetPath);
        } catch (FileAlreadyExistsException e) {
            // mkdir is idempotent for folders, but a file with the same name is an error
            if (!Files.isDirectory(targetPath, LinkOption.NOFOLLOW_LINKS)) {
                throw e;
            }
        }
        return new LocalFile(targetPath, provider);
    }

    @Override
    public String toString() {
        return "local:" + path.toAbsolutePath().toString() + (provider.isReadOnly() ? " (read-only)" : "");
    }
}

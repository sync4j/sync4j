package com.fathzer.sync4j;

import java.io.IOException;
import java.util.List;
import java.util.function.LongConsumer;

import jakarta.annotation.Nonnull;

/**
 * A folder.
 */
public interface Folder extends Entry {
    /**
     * List the direct children of this file.
     * @return the list of children
     * @throws IOException if an I/O error occurs or if this file is not a folder
     */
	@Nonnull
    List<Entry> list() throws IOException;

    /**
     * Preload the tree structure of this folder (this is the fast-list feature). 
     * <br>
     * The default implementation throws an {@link UnsupportedOperationException} which is the expected behavior
     * if the provider does not support the fast-list feature.
     * @return this folder or a new folder with the same path but with the tree structure preloaded.
     * <br>If the folder is already preloaded, this method returns this folder and does nothing.
     * @throws IOException if an I/O error occurs
     * @throws UnsupportedOperationException if the provider does not support the fast-list feature
     * @see FileProvider#isFastListSupported()
     */
    @Nonnull
    default Folder preload() throws IOException {
        throw new UnsupportedOperationException("Preload (fast list) is not supported");
    }

    /**
     * Copy a file in this folder.
     * <br>
     * If the file already exists, it is overwritten.
     * @param fileName the name of the file to write (can't be empty or null, can't contain path separator)
     * @param content the content of the file to write (can't be null)
     * @param progressListener an optional listener to track copy progress (can be null).
     * <br>The long sent to the listener is the number of bytes copied since the begining of the copy.
     * @return the copied file. Its content, last modified time and creation time are copied from the source file.
     * <br>Please note that the copy of the creation time may not be performed on all FileProviders (this attribute is typically immutable on most Linux file systems).
     * @throws IOException if an I/O error occurs
     */
    @Nonnull
    File copy(@Nonnull String fileName, @Nonnull File content, LongConsumer progressListener) throws IOException;
    
    /**
     * Create a new folder in this folder.
     * <br>This method is idempotent: if a folder with the same name already exists, nothing is created and that folder is returned
     * (this makes the operation safe to retry, which matters for remote providers).
     * @param folderName the name of the folder to create (can't be empty or null, can't contain path separator)
     * @return the created (or already existing) folder
     * @throws java.nio.file.FileAlreadyExistsException if a <b>file</b> with the same name already exists
     * @throws java.io.FileNotFoundException if this folder does not exist (or a {@link java.nio.file.NoSuchFileException})
     * @throws RetryableIOException if a transient error occurs
     * @throws IOException if another I/O error occurs (creating the directory is not authorized, etc...)
     */
    @Nonnull
    Folder mkdir(@Nonnull String folderName) throws IOException; 

    /**
     * Check if a file name is valid.
     * @param fileName the file name to check
     * @throws NullPointerException if the file name is null
     * @throws IllegalArgumentException if the file name is empty, <code>.</code>, <code>..</code> or contains a path separator
     */
    default void checkFileName(@Nonnull String fileName) {
        if (fileName.trim().isEmpty() || fileName.contains("/") || FileProvider.isRelativeName(fileName)) {
            throw new IllegalArgumentException("File name (" + fileName + ") cannot be empty, . or .., or contain path separator");
        }
    }
}

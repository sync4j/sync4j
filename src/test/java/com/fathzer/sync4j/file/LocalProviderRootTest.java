package com.fathzer.sync4j.file;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Checks that nothing can go out of the root of a local provider. */
class LocalProviderRootTest {
    @TempDir
    Path tmp;

    @Test
    void testTheResolvedPathsStayUnderTheRoot() throws IOException {
        final Path root = Files.createDirectory(tmp.resolve("root"));
        try (LocalProvider provider = new LocalProvider(root)) {
            assertEquals(root.resolve("a/b"), provider.resolve(provider.rootPath, "a/b"));
            // The names are checked before, but the file system can have other ways to go out of a folder (on Windows, for instance): the result is checked too
            assertThrows(IllegalArgumentException.class, () -> provider.resolve(provider.rootPath, ".."));
            assertThrows(IllegalArgumentException.class, () -> provider.resolve(provider.rootPath, "a/../../other"));
            final Path subFolder = provider.rootPath.resolve("a");
            assertThrows(IllegalArgumentException.class, () -> provider.resolve(subFolder, "../../other"));
            final String outside = tmp.resolve("other").toString();
            assertThrows(IllegalArgumentException.class, () -> provider.resolve(provider.rootPath, outside));
        }
    }

    @Test
    void testARootWithDotsIsNormalized() throws IOException {
        // The root comes from the configuration: it can have .. (the choice of the administrator)
        final Path root = Files.createDirectories(tmp.resolve("a/root"));
        Files.createDirectory(tmp.resolve("b"));
        try (LocalProvider provider = new LocalProvider(tmp.resolve("b/../a/root"))) {
            assertEquals(root, provider.rootPath);
            // The root has no parent
            assertEquals(null, provider.get("/").getParent());
            Files.writeString(root.resolve("file.txt"), "content");
            assertTrue(provider.get("/file.txt").exists());
        }
    }
}

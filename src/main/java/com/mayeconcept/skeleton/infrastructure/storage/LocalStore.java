package com.mayeconcept.skeleton.infrastructure.storage;

import java.io.*;
import java.nio.file.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.storage", havingValue = "local")
public class LocalStore implements ObjectStore {
    private final Path root;

    public LocalStore(@Value("${STORAGE_PATH:./uploads}") String directory) {
        root = Path.of(directory).toAbsolutePath().normalize();
    }

    private Path path(String key) {
        if (!key.matches("[0-9a-f-]{36}_[0-9a-f-]{36}"))
            throw new IllegalArgumentException("Invalid storage key");
        return root.resolve(key);
    }

    public void write(String key, InputStream stream, long size, String mime) throws IOException {
        var target = path(key);
        Files.createDirectories(root);
        Files.copy(stream, target);
    }

    public InputStream read(String key) throws IOException {
        return Files.newInputStream(path(key), LinkOption.NOFOLLOW_LINKS);
    }

    public void delete(String key) throws IOException {
        Files.deleteIfExists(path(key));
    }
}

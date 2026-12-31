package com.mayeconcept.skeleton.service;

import com.mayeconcept.skeleton.common.exception.Problem;
import com.mayeconcept.skeleton.infrastructure.storage.ObjectStore;
import java.io.*;
import java.net.URI;
import java.nio.file.*;
import java.util.*;
import javax.imageio.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.util.unit.DataSize;

@Service
public class StorageService {
    private final ObjectStore store;
    private final long limit;

    public StorageService(ObjectStore store, @Value("${MAX_FILE_SIZE:10MB}") DataSize size) {
        this.store = store;
        limit = size.toBytes();
    }

    private String key(UUID id) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) throw Problem.denied();
        return UUID.fromString(auth.getName()) + "_" + id;
    }

    public UUID upload(InputStream stream) throws IOException {
        UUID id = UUID.randomUUID();
        String key = key(id);
        var temp = Files.createTempFile("upload-", ".tmp");
        try {
            try (var out = Files.newOutputStream(temp)) {
                byte[] buffer = new byte[8192];
                long total = 0;
                int read;
                while ((read = stream.read(buffer)) != -1) {
                    total += read;
                    if (total > limit) throw Problem.invalid();
                    out.write(buffer, 0, read);
                }
            }
            String mime;
            try (var data = ImageIO.createImageInputStream(temp.toFile())) {
                var readers = ImageIO.getImageReaders(data);
                if (!readers.hasNext()) throw Problem.invalid();
                var reader = readers.next();
                try {
                    reader.setInput(data);
                    mime =
                            switch (reader.getFormatName().toLowerCase(Locale.ROOT)) {
                                case "png" -> "image/png";
                                case "jpeg" -> "image/jpeg";
                                default -> throw Problem.invalid();
                            };
                    if ((long) reader.getWidth(0) * reader.getHeight(0) > 16000000)
                        throw Problem.invalid();
                    reader.read(0);
                } finally {
                    reader.dispose();
                }
            } catch (IIOException e) {
                throw Problem.invalid();
            }
            try (var in = Files.newInputStream(temp)) {
                store.write(key, in, Files.size(temp), mime);
            }
            return id;
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    public InputStream download(UUID id) throws IOException {
        return store.read(key(id));
    }

    public void delete(UUID id) throws IOException {
        store.delete(key(id));
    }

    public Optional<URI> signedUrl(UUID id) {
        return store.signedUrl(key(id));
    }
}

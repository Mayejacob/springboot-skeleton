package com.mayeconcept.skeleton.infrastructure.storage;

import java.io.*;
import java.net.URI;
import java.util.Optional;

public interface ObjectStore {
    void write(String key, InputStream stream, long size, String mime) throws IOException;

    InputStream read(String key) throws IOException;

    void delete(String key) throws IOException;

    default Optional<URI> signedUrl(String key) {
        return Optional.empty();
    }
}

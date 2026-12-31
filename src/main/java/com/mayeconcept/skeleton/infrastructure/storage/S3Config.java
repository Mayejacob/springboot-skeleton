package com.mayeconcept.skeleton.infrastructure.storage;

import java.io.*;
import java.net.URI;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.*;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@Configuration
@ConditionalOnProperty(name = "app.storage", havingValue = "s3")
public class S3Config {
    @Bean
    S3Client s3Client(
            @Value("${S3_REGION}") String region, @Value("${S3_ENDPOINT:}") String endpoint) {
        var b = S3Client.builder().region(Region.of(region));
        if (!endpoint.isBlank()) b.endpointOverride(URI.create(endpoint)).forcePathStyle(true);
        return b.build();
    }

    @Bean
    S3Presigner signer(
            @Value("${S3_REGION}") String region, @Value("${S3_ENDPOINT:}") String endpoint) {
        var b = S3Presigner.builder().region(Region.of(region));
        if (!endpoint.isBlank())
            b.endpointOverride(URI.create(endpoint))
                    .serviceConfiguration(
                            S3Configuration.builder().pathStyleAccessEnabled(true).build());
        return b.build();
    }

    @Bean
    ObjectStore s3Store(S3Client client, S3Presigner signer, @Value("${S3_BUCKET}") String bucket) {
        return new ObjectStore() {
            public void write(String key, InputStream stream, long size, String mime) {
                client.putObject(
                        b -> b.bucket(bucket).key(key).contentType(mime),
                        RequestBody.fromInputStream(stream, size));
            }

            public InputStream read(String key) {
                return client.getObject(b -> b.bucket(bucket).key(key));
            }

            public void delete(String key) {
                client.deleteObject(b -> b.bucket(bucket).key(key));
            }

            public Optional<URI> signedUrl(String key) {
                return Optional.of(
                        URI.create(
                                signer.presignGetObject(b ->
                                                b.signatureDuration(java.time.Duration.ofMinutes(5))
                                                        .getObjectRequest(
                                                                r -> r.bucket(bucket).key(key)))
                                        .url()
                                        .toString()));
            }
        };
    }
}

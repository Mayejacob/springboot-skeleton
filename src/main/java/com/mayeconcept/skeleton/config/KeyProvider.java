package com.mayeconcept.skeleton.config;

import java.nio.file.*;
import java.security.*;
import java.security.interfaces.*;
import java.util.*;
import org.springframework.core.env.Environment;
import org.springframework.security.converter.RsaKeyConverters;
import org.springframework.stereotype.Component;

@Component
public class KeyProvider {
    final RSAPrivateKey secret;
    public final RSAPublicKey key;

    public KeyProvider(AuthSettings settings, Environment env) throws Exception {
        if (settings.privateKey().isBlank()
                && settings.publicKey().isBlank()
                && env.matchesProfiles("test", "dev")
                && !env.matchesProfiles("prod", "staging")) {
            var generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            var pair = generator.generateKeyPair();
            secret = (RSAPrivateKey) pair.getPrivate();
            key = (RSAPublicKey) pair.getPublic();
        } else {
            if (settings.privateKey().isBlank() || settings.publicKey().isBlank())
                throw new IllegalStateException(
                        "Set JWT_PRIVATE_KEY_PATH and JWT_PUBLIC_KEY_PATH to readable files");
            try (var a = Files.newInputStream(Path.of(settings.privateKey()));
                    var b = Files.newInputStream(Path.of(settings.publicKey()))) {
                secret = RsaKeyConverters.pkcs8().convert(a);
                key = RsaKeyConverters.x509().convert(b);
                if (key.getModulus().bitLength() < 2048
                        || !key.getModulus().equals(secret.getModulus()))
                    throw new IllegalArgumentException("Invalid RSA key pair");
            }
        }
    }
}

package co.istad.iam_service.security;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.UUID;

/**
 * Persists the OAuth2/OIDC RSA signing key across iam-service restarts so active
 * user JWTs and BFF/Gateway JWKS caches remain valid after a restart.
 *
 * Resolution order:
 * 1. Environment variable / property `iam.jwk.json` (raw JWK JSON, ideal for K8s Secrets)
 * 2. Persistent file at `iam.jwk.key-file` (defaults to `${user.home}/.a8s/iam-jwk.json`)
 * 3. Generate a new 2048-bit RSA key once and save it to `iam.jwk.key-file`
 */
@Configuration
@Slf4j
public class PersistentJwkConfig {

    @Value("${iam.jwk.json:}")
    private String jwkJsonEnv;

    @Value("${iam.jwk.key-file:${user.home}/.a8s/iam-jwk.json}")
    private String keyFilePath;

    @Bean
    public JWKSource<SecurityContext> jwkSource() {
        RSAKey rsaKey = loadOrCreateRsaKey();
        return new ImmutableJWKSet<>(new JWKSet(rsaKey));
    }

    private RSAKey loadOrCreateRsaKey() {
        if (jwkJsonEnv != null && !jwkJsonEnv.isBlank()) {
            try {
                RSAKey parsed = RSAKey.parse(jwkJsonEnv.trim());
                log.info("Loaded persistent RSA signing key from iam.jwk.json (kid={})", parsed.getKeyID());
                return parsed;
            } catch (Exception ex) {
                log.warn("Failed to parse iam.jwk.json ({}); falling back to key file.", ex.getMessage());
            }
        }

        Path path = Path.of(keyFilePath);
        if (Files.exists(path)) {
            try {
                String content = Files.readString(path, StandardCharsets.UTF_8).trim();
                if (!content.isBlank()) {
                    RSAKey parsed = RSAKey.parse(content);
                    log.info("Loaded persistent RSA signing key from {} (kid={})", path.toAbsolutePath(), parsed.getKeyID());
                    return parsed;
                }
            } catch (Exception ex) {
                log.warn("Failed to read RSA key from {} ({}); regenerating.", path.toAbsolutePath(), ex.getMessage());
            }
        }

        RSAKey generated = generateNewRsaKey();
        try {
            if (path.getParent() != null) {
                Files.createDirectories(path.getParent());
            }
            Files.writeString(path, generated.toJSONString(), StandardCharsets.UTF_8);
            log.info("Generated and persisted new RSA signing key at {} (kid={})", path.toAbsolutePath(), generated.getKeyID());
        } catch (Exception ex) {
            log.warn("Generated RSA signing key (kid={}) but could not persist to {}: {}",
                    generated.getKeyID(), path.toAbsolutePath(), ex.getMessage());
        }
        return generated;
    }

    private static RSAKey generateNewRsaKey() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            KeyPair keyPair = generator.generateKeyPair();
            RSAPublicKey publicKey = (RSAPublicKey) keyPair.getPublic();
            RSAPrivateKey privateKey = (RSAPrivateKey) keyPair.getPrivate();
            return new RSAKey.Builder(publicKey)
                    .privateKey(privateKey)
                    .keyID("a8s-iam-" + UUID.randomUUID())
                    .build();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to generate RSA signing key", ex);
        }
    }
}

package co.istad.provisioner.infrastructure.security;

import co.istad.provisioner.infrastructure.config.ProvisionerProperties;
import co.istad.provisioner.service.port.output.ClusterSecretPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * AES-256-GCM encryptor for storing per-cluster ephemeral SSH private keys safely in PostgreSQL
 * so scale/destroy jobs survive Kubernetes pod restarts without leaving plaintext keys on disk.
 */
@Component
@RequiredArgsConstructor
public class ClusterSecretEncryptor implements ClusterSecretPort {

    private static final int GCM_IV_LEN = 12;
    private static final int GCM_TAG_BITS = 128;

    private final ProvisionerProperties properties;
    private final SecureRandom secureRandom = new SecureRandom();

    public String encrypt(String plaintext) {
        if (plaintext == null || plaintext.isBlank()) return null;
        try {
            byte[] iv = new byte[GCM_IV_LEN];
            secureRandom.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, deriveKey(), new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] cipherBytes = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            byte[] combined = new byte[iv.length + cipherBytes.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(cipherBytes, 0, combined, iv.length, cipherBytes.length);
            return "ENC:v1:" + Base64.getEncoder().encodeToString(combined);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to encrypt cluster SSH key", ex);
        }
    }

    @Override
    public String decrypt(String ciphertext) {
        if (ciphertext == null || ciphertext.isBlank()) return null;
        if (!ciphertext.startsWith("ENC:v1:")) return ciphertext;
        try {
            byte[] combined = Base64.getDecoder().decode(ciphertext.substring("ENC:v1:".length()));
            byte[] iv = new byte[GCM_IV_LEN];
            byte[] cipherBytes = new byte[combined.length - GCM_IV_LEN];
            System.arraycopy(combined, 0, iv, 0, GCM_IV_LEN);
            System.arraycopy(combined, GCM_IV_LEN, cipherBytes, 0, cipherBytes.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, deriveKey(), new GCMParameterSpec(GCM_TAG_BITS, iv));
            return new String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to decrypt cluster SSH key", ex);
        }
    }

    private SecretKeySpec deriveKey() throws Exception {
        String raw = properties.getSecretEncryptionKey() != null
                ? properties.getSecretEncryptionKey()
                : "a8s-dev-default-32byte-masterkey";
        byte[] keyBytes = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
        return new SecretKeySpec(keyBytes, "AES");
    }
}

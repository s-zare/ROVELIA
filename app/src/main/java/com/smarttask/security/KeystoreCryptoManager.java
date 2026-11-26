package com.smarttask.security;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Provides authenticated encryption (AES-256-GCM) for SmartTask backup data.
 * Supports:
 * 1) Device-local encryption backed by Android Keystore (no key material leaves hardware/keystore).
 * 2) Portable password-based encryption using PBKDF2WithHmacSHA256 (100,000 iterations, random 16-byte salt,
 *    random 12-byte IV, 128-bit GCM authentication tag).
 */
public final class KeystoreCryptoManager {

    private static final String ANDROID_KEYSTORE = "AndroidKeyStore";
    private static final String KEYSTORE_ALIAS = "smarttask_backup_master_key_v1";
    private static final String AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding";
    private static final String PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256";

    private static final int GCM_TAG_BITS = 128;
    private static final int GCM_IV_BYTES = 12;
    private static final int SALT_BYTES = 16;
    private static final int KEY_BITS = 256;
    public static final int MIN_EXPORT_PASSPHRASE = 12;
    // OWASP 2023 guidance for PBKDF2-HMAC-SHA256. Older backups keep the count stored in their envelope.
    private static final int PBKDF2_ITERATIONS = 600_000;
    private static final int MIN_ACCEPTED_ITERATIONS = 10_000;
    private static final int MAX_ACCEPTED_ITERATIONS = 2_000_000;

    public static final String ENVELOPE_TYPE_PORTABLE_PBKDF2 = "AES_256_GCM_PBKDF2_V1";
    public static final String ENVELOPE_TYPE_KEYSTORE_LOCAL = "AES_256_GCM_KEYSTORE_V1";

    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * Encrypts plaintext UTF-8 JSON into a self-contained JSON cryptographic envelope
     * using a user-supplied passphrase and PBKDF2WithHmacSHA256 + AES-256-GCM.
     */
    public String encryptWithPassphrase(String plaintextUtf8, char[] passphrase) throws GeneralSecurityException {
        if (plaintextUtf8 == null) {
            throw new GeneralSecurityException("Plaintext cannot be null");
        }
        if (passphrase == null || passphrase.length < MIN_EXPORT_PASSPHRASE) {
            throw new GeneralSecurityException("Passphrase must be at least 12 characters");
        }
        byte[] salt = new byte[SALT_BYTES];
        byte[] iv = new byte[GCM_IV_BYTES];
        secureRandom.nextBytes(salt);
        secureRandom.nextBytes(iv);

        SecretKey secretKey = deriveAesKey(passphrase, salt, PBKDF2_ITERATIONS);
        Cipher cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION);
        GCMParameterSpec spec = new GCMParameterSpec(GCM_TAG_BITS, iv);
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, spec);

        byte[] ciphertext = cipher.doFinal(plaintextUtf8.getBytes(StandardCharsets.UTF_8));
        String saltB64 = Base64.getEncoder().encodeToString(salt);
        String ivB64 = Base64.getEncoder().encodeToString(iv);
        String cipherB64 = Base64.getEncoder().encodeToString(ciphertext);
        return "{\"envelopeVersion\":1,\"cipherType\":\"" + ENVELOPE_TYPE_PORTABLE_PBKDF2
                + "\",\"iterations\":" + PBKDF2_ITERATIONS
                + ",\"salt\":\"" + saltB64
                + "\",\"iv\":\"" + ivB64
                + "\",\"ciphertext\":\"" + cipherB64 + "\"}";
    }

    /**
     * Decrypts a portable PBKDF2 AES-256-GCM envelope using the provided passphrase.
     */
    public String decryptWithPassphrase(String envelopeJson, char[] passphrase) throws GeneralSecurityException {
        if (envelopeJson == null || passphrase == null || passphrase.length == 0) {
            throw new GeneralSecurityException("Invalid encrypted envelope or passphrase");
        }
        try {
            String cipherType = extractJsonStringField(envelopeJson, "cipherType");
            if (!ENVELOPE_TYPE_PORTABLE_PBKDF2.equals(cipherType)) {
                throw new GeneralSecurityException("Unsupported cipherType");
            }
            int iterations = extractJsonIntField(envelopeJson, "iterations", -1);
            if (iterations < MIN_ACCEPTED_ITERATIONS || iterations > MAX_ACCEPTED_ITERATIONS) {
                throw new GeneralSecurityException("Invalid PBKDF2 iteration count");
            }
            String saltStr = extractJsonStringField(envelopeJson, "salt");
            String ivStr = extractJsonStringField(envelopeJson, "iv");
            String cipherStr = extractJsonStringField(envelopeJson, "ciphertext");
            if (saltStr == null || ivStr == null || cipherStr == null) {
                throw new GeneralSecurityException("Missing cryptographic envelope fields");
            }
            byte[] salt = Base64.getDecoder().decode(saltStr);
            byte[] iv = Base64.getDecoder().decode(ivStr);
            byte[] ciphertext = Base64.getDecoder().decode(cipherStr);

            if (salt.length != SALT_BYTES || iv.length != GCM_IV_BYTES) {
                throw new GeneralSecurityException("Invalid cryptographic nonce or salt length");
            }

            SecretKey secretKey = deriveAesKey(passphrase, salt, iterations);
            Cipher cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION);
            GCMParameterSpec spec = new GCMParameterSpec(GCM_TAG_BITS, iv);
            cipher.init(Cipher.DECRYPT_MODE, secretKey, spec);

            byte[] plainBytes = cipher.doFinal(ciphertext);
            return new String(plainBytes, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException gse) {
            throw gse;
        } catch (Exception e) {
            throw new GeneralSecurityException("Failed to parse or decrypt backup envelope", e);
        }
    }

    /**
     * Encrypts plaintext using a hardware/system-backed AndroidKeyStore AES-256-GCM key.
     */
    public String encryptWithAndroidKeystore(String plaintextUtf8) throws GeneralSecurityException {
        SecretKey secretKey = getOrCreateKeystoreKey();
        Cipher cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION);
        cipher.init(Cipher.ENCRYPT_MODE, secretKey);
        byte[] iv = cipher.getIV();
        byte[] ciphertext = cipher.doFinal(plaintextUtf8.getBytes(StandardCharsets.UTF_8));
        String ivB64 = Base64.getEncoder().encodeToString(iv);
        String cipherB64 = Base64.getEncoder().encodeToString(ciphertext);
        return "{\"envelopeVersion\":1,\"cipherType\":\"" + ENVELOPE_TYPE_KEYSTORE_LOCAL
                + "\",\"iv\":\"" + ivB64
                + "\",\"ciphertext\":\"" + cipherB64 + "\"}";
    }

    /**
     * Decrypts a device-local AndroidKeyStore AES-256-GCM envelope.
     */
    public String decryptWithAndroidKeystore(String envelopeJson) throws GeneralSecurityException {
        try {
            String cipherType = extractJsonStringField(envelopeJson, "cipherType");
            if (!ENVELOPE_TYPE_KEYSTORE_LOCAL.equals(cipherType)) {
                throw new GeneralSecurityException("Unsupported keystore cipherType");
            }
            String ivStr = extractJsonStringField(envelopeJson, "iv");
            String cipherStr = extractJsonStringField(envelopeJson, "ciphertext");
            if (ivStr == null || cipherStr == null) {
                throw new GeneralSecurityException("Missing keystore envelope fields");
            }
            byte[] iv = Base64.getDecoder().decode(ivStr);
            byte[] ciphertext = Base64.getDecoder().decode(cipherStr);
            SecretKey secretKey = getOrCreateKeystoreKey();
            Cipher cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION);
            GCMParameterSpec spec = new GCMParameterSpec(GCM_TAG_BITS, iv);
            cipher.init(Cipher.DECRYPT_MODE, secretKey, spec);
            byte[] plainBytes = cipher.doFinal(ciphertext);
            return new String(plainBytes, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException gse) {
            throw gse;
        } catch (Exception e) {
            throw new GeneralSecurityException("Failed to decrypt Keystore envelope", e);
        }
    }

    private static String extractJsonStringField(String json, String key) {
        Pattern p = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\"([^\"]*)\"");
        Matcher m = p.matcher(json);
        return m.find() ? m.group(1) : null;
    }

    private static int extractJsonIntField(String json, String key, int defaultValue) {
        Pattern p = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*(\\d+)");
        Matcher m = p.matcher(json);
        if (m.find()) {
            try {
                return Integer.parseInt(m.group(1));
            } catch (NumberFormatException ignored) {
                return defaultValue;
            }
        }
        return defaultValue;
    }

    private SecretKey deriveAesKey(char[] passphrase, byte[] salt, int iterations) throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(passphrase, salt, iterations, KEY_BITS);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM);
            byte[] keyBytes = factory.generateSecret(spec).getEncoded();
            try {
                return new SecretKeySpec(keyBytes, KeyProperties.KEY_ALGORITHM_AES);
            } finally {
                Arrays.fill(keyBytes, (byte) 0);
            }
        } finally {
            spec.clearPassword();
        }
    }

    private SecretKey getOrCreateKeystoreKey() throws GeneralSecurityException {
        try {
            KeyStore keyStore = KeyStore.getInstance(ANDROID_KEYSTORE);
            keyStore.load(null);
            KeyStore.Entry existing = keyStore.getEntry(KEYSTORE_ALIAS, null);
            if (existing instanceof KeyStore.SecretKeyEntry) {
                return ((KeyStore.SecretKeyEntry) existing).getSecretKey();
            }

            KeyGenerator keyGenerator = KeyGenerator.getInstance(
                    KeyProperties.KEY_ALGORITHM_AES,
                    ANDROID_KEYSTORE
            );
            KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(
                    KEYSTORE_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT
            )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(KEY_BITS)
                    .setRandomizedEncryptionRequired(true)
                    .build();
            keyGenerator.init(spec);
            return keyGenerator.generateKey();
        } catch (GeneralSecurityException gse) {
            throw gse;
        } catch (Exception e) {
            throw new GeneralSecurityException("AndroidKeyStore initialization failed", e);
        }
    }
}

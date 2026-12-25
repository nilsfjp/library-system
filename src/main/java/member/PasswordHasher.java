package member;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

public final class PasswordHasher {

    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final String FORMAT_PREFIX = "pbkdf2_sha256";
    private static final int ITERATIONS = 120_000;
    private static final int MAX_ITERATIONS = 1_000_000;
    private static final int SALT_BYTES = 16;
    private static final int MAX_SALT_BYTES = 64;
    private static final int KEY_LENGTH_BITS = 256;
    private static final int MAX_KEY_BYTES = 64;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final String DUMMY_HASH =
            "pbkdf2_sha256$120000$AAAAAAAAAAAAAAAAAAAAAA==$AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=";

    private PasswordHasher() {
    }

    public static String hash(String rawPassword) {
        return hash(rawPassword, ITERATIONS);
    }

    static String hash(String rawPassword, int iterations) {
        if (rawPassword == null || rawPassword.isBlank()) {
            throw new IllegalArgumentException("Password cannot be empty.");
        }
        if (iterations <= 0 || iterations > MAX_ITERATIONS) {
            throw new IllegalArgumentException("Iteration count must be between 1 and " + MAX_ITERATIONS + ".");
        }

        byte[] salt = new byte[SALT_BYTES];
        SECURE_RANDOM.nextBytes(salt);
        byte[] derivedKey = deriveKey(rawPassword, salt, iterations, KEY_LENGTH_BITS);

        return FORMAT_PREFIX + "$"
                + iterations + "$"
                + Base64.getEncoder().encodeToString(salt) + "$"
                + Base64.getEncoder().encodeToString(derivedKey);
    }

    public static boolean verify(String rawPassword, String storedPassword) {
        if (rawPassword == null || storedPassword == null || storedPassword.isEmpty()) {
            return false;
        }

        if (isHashed(storedPassword)) {
            return verifyPbkdf2(rawPassword, storedPassword);
        }

        return MessageDigest.isEqual(
                storedPassword.getBytes(StandardCharsets.UTF_8),
                rawPassword.getBytes(StandardCharsets.UTF_8)
        );
    }

    public static void verifyDummy(String rawPassword) {
        if (rawPassword != null && !rawPassword.isEmpty()) {
            verifyPbkdf2(rawPassword, DUMMY_HASH);
        }
    }

    public static boolean isHashed(String storedPassword) {
        return storedPassword != null && storedPassword.startsWith(FORMAT_PREFIX + "$");
    }

    public static boolean needsUpgrade(String storedPassword) {
        if (!isHashed(storedPassword)) {
            return true;
        }

        String[] parts = storedPassword.split("\\$");
        if (parts.length != 4) {
            return true;
        }

        try {
            int storedIterations = Integer.parseInt(parts[1]);
            return storedIterations < ITERATIONS;
        } catch (NumberFormatException e) {
            return true;
        }
    }

    private static boolean verifyPbkdf2(String rawPassword, String storedPassword) {
        String[] parts = storedPassword.split("\\$");
        if (parts.length != 4 || !FORMAT_PREFIX.equals(parts[0])) {
            return false;
        }

        int iterations;
        byte[] salt;
        byte[] expectedHash;
        try {
            iterations = Integer.parseInt(parts[1]);
            if (iterations <= 0 || iterations > MAX_ITERATIONS) {
                return false;
            }
            salt = Base64.getDecoder().decode(parts[2]);
            expectedHash = Base64.getDecoder().decode(parts[3]);
        } catch (IllegalArgumentException e) {
            return false;
        }

        if (salt.length == 0 || salt.length > MAX_SALT_BYTES
                || expectedHash.length == 0 || expectedHash.length > MAX_KEY_BYTES) {
            return false;
        }

        byte[] candidateHash = deriveKey(rawPassword, salt, iterations, expectedHash.length * 8);
        return MessageDigest.isEqual(expectedHash, candidateHash);
    }

    private static byte[] deriveKey(String rawPassword, byte[] salt, int iterations, int keyLengthBits) {
        PBEKeySpec spec = new PBEKeySpec(rawPassword.toCharArray(), salt, iterations, keyLengthBits);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance(ALGORITHM);
            return factory.generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Failed to hash password with " + ALGORITHM, e);
        } finally {
            spec.clearPassword();
        }
    }
}

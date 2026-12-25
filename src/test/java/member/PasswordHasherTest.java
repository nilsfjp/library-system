package member;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordHasherTest {

    @Test
    void hashProducesSaltedPbkdf2FormatThatVerifiesCorrectly() {
        String hash1 = PasswordHasher.hash("QaMzTpLs");
        String hash2 = PasswordHasher.hash("QaMzTpLs");

        assertTrue(PasswordHasher.isHashed(hash1));
        assertTrue(hash1.startsWith("pbkdf2_sha256$"));
        assertTrue(hash1.length() <= 255);
        assertNotEquals(hash1, hash2);

        assertTrue(PasswordHasher.verify("QaMzTpLs", hash1));
        assertTrue(PasswordHasher.verify("QaMzTpLs", hash2));
        assertFalse(PasswordHasher.verify("WrongPassword", hash1));
        assertFalse(PasswordHasher.needsUpgrade(hash1));
    }

    @Test
    void verifySupportsLegacyPlaintextPasswordsAndFlagsUpgrade() {
        String legacySeedPassword = "QaMzTpLs";

        assertFalse(PasswordHasher.isHashed(legacySeedPassword));
        assertTrue(PasswordHasher.needsUpgrade(legacySeedPassword));
        assertTrue(PasswordHasher.verify("QaMzTpLs", legacySeedPassword));
        assertFalse(PasswordHasher.verify("qamztpls", legacySeedPassword));
        assertFalse(PasswordHasher.verify("OtherPass", legacySeedPassword));
    }

    @Test
    void needsUpgradeFlagsLowerIterationPbkdf2Hash() {
        String weakerHash = PasswordHasher.hash("PlMnBcXa", 10_000);

        assertTrue(PasswordHasher.isHashed(weakerHash));
        assertTrue(PasswordHasher.verify("PlMnBcXa", weakerHash));
        assertTrue(PasswordHasher.needsUpgrade(weakerHash));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "pbkdf2_sha256$",
            "pbkdf2_sha256$120000$onlythree",
            "pbkdf2_sha256$notanumber$AAAA$BBBB",
            "pbkdf2_sha256$0$AAAA$BBBB",
            "pbkdf2_sha256$-5$AAAA$BBBB",
            "pbkdf2_sha256$2147483647$AAAA$BBBB",
            "pbkdf2_sha256$120000$%%%invalid%%%$BBBB",
            "pbkdf2_sha256$120000$$BBBB"
    })
    void verifySafelyRejectsMalformedHashedStrings(String malformed) {
        assertFalse(PasswordHasher.verify("anyPassword", malformed));
    }

    @Test
    void verifyDummyRunsCleanlyAndHashRejectsExcessiveIterations() {
        assertDoesNotThrow(() -> PasswordHasher.verifyDummy("nonexistent-user-password"));
        assertDoesNotThrow(() -> PasswordHasher.verifyDummy(null));
        assertThrows(IllegalArgumentException.class, () -> PasswordHasher.hash("valid", 1_000_001));
    }

    @Test
    void verifyHandlesNullAndEmptyInputsSafely() {
        assertFalse(PasswordHasher.verify(null, "QaMzTpLs"));
        assertFalse(PasswordHasher.verify("QaMzTpLs", null));
        assertFalse(PasswordHasher.verify("QaMzTpLs", ""));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void hashRejectsNullOrBlankPasswords(String invalidPassword) {
        assertThrows(IllegalArgumentException.class, () -> PasswordHasher.hash(invalidPassword));
    }
}

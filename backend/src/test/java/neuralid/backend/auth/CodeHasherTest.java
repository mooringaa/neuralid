package neuralid.backend.auth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CodeHasherTest {

    private static final String PEPPER = "test-pepper-0123456789-abcdefghijklmnop";

    @Test
    void hmacIsDeterministicHexAndKeyed() {
        CodeHasher a = new CodeHasher(PEPPER);
        String h = a.hashParticipantCode("K7QFM2XP9DTA");
        assertTrue(h.matches("[0-9a-f]{64}"));
        assertEquals(h, new CodeHasher(PEPPER).hashParticipantCode("K7QFM2XP9DTA"));
        assertNotEquals(h, a.hashParticipantCode("K7QFM2XP9DTB"));
        assertNotEquals(h, new CodeHasher(PEPPER + "x").hashParticipantCode("K7QFM2XP9DTA"));
    }

    @Test
    void knownHmacVector() {
        // printf 'K7QFM2XP9DTA' | openssl dgst -sha256 -hmac 'test-pepper-0123456789-abcdefghijklmnop'
        assertEquals(KNOWN, new CodeHasher(PEPPER).hashParticipantCode("K7QFM2XP9DTA"));
    }

    @Test
    void rejectsMissingOrShortPepper() {
        assertThrows(IllegalStateException.class, () -> new CodeHasher(null));
        assertThrows(IllegalStateException.class, () -> new CodeHasher(""));
        assertThrows(IllegalStateException.class, () -> new CodeHasher("x".repeat(CodeHasher.MIN_PEPPER_LENGTH - 1)));
    }

    @Test
    void tokenHashIsSha256Hex() {
        // printf 'abc' | shasum -a 256
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", CodeHasher.hashToken("abc"));
    }

    private static final String KNOWN = "eecaa43f057daf8a0ad023a2d54037fbe2d6f9c6fe48c9374eed19af76256a5d";
}

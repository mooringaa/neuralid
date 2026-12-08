package neuralid.backend.auth;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParticipantCodesTest {

    @Test
    void generatedCodeHasDisplayFormatAndNormalizes() {
        for (int i = 0; i < 200; i++) {
            String code = ParticipantCodes.generate();
            assertTrue(code.matches("[0-9A-HJKMNP-TV-Z]{4}-[0-9A-HJKMNP-TV-Z]{4}-[0-9A-HJKMNP-TV-Z]{4}"), code);
            assertEquals(code.replace("-", ""), ParticipantCodes.normalize(code));
        }
    }

    @Test
    void generatedCodesAreNotRepeated() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 10_000; i++) {
            assertTrue(seen.add(ParticipantCodes.generate()));
        }
    }

    @Test
    void normalizeIgnoresCaseDashesAndSpaces() {
        assertEquals("K7QFM2XP9DTA", ParticipantCodes.normalize(" k7qf-m2xp 9dta "));
        assertEquals("K7QFM2XP9DTA", ParticipantCodes.normalize("K7QFM2XP9DTA"));
    }

    @Test
    void normalizeAppliesCrockfordAliases() {
        // O → 0, I ve L → 1
        assertEquals("000011110000", ParticipantCodes.normalize("OoO0-IlLi-oooo"));
    }

    @Test
    void normalizeRejectsWrongLengthOrCharacters() {
        assertNull(ParticipantCodes.normalize(null));
        assertNull(ParticipantCodes.normalize(""));
        assertNull(ParticipantCodes.normalize("P07"));             // eski format
        assertNull(ParticipantCodes.normalize("K7QF-M2XP-9DT"));   // 11 karakter
        assertNull(ParticipantCodes.normalize("K7QF-M2XP-9DTAB")); // 13 karakter
        assertNull(ParticipantCodes.normalize("K7QF-M2XP-9DTU"));  // U alfabede yok
        assertNull(ParticipantCodes.normalize("K7QF-M2XP-9DT!"));
        assertNull(ParticipantCodes.normalize("Ç7QF-M2XP-9DTA"));
        assertNull(ParticipantCodes.normalize("A".repeat(65)));
    }
}

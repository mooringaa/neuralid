package neuralid.backend.auth;

import neuralid.backend.db.Participant;
import neuralid.backend.db.ParticipantCode;
import neuralid.backend.db.ParticipantCodeRepository;
import neuralid.backend.db.ParticipantRepository;
import neuralid.backend.service.InvalidSessionRequestException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AuthServiceTest {

    private static final Instant T0 = Instant.parse("2026-12-08T10:00:00Z");
    private static final String CODE = "K7QF-M2XP-9DTA";

    private final ParticipantCodeRepository codes = mock(ParticipantCodeRepository.class);
    private final ParticipantRepository participants = mock(ParticipantRepository.class);
    private final AuthTokenService tokens = mock(AuthTokenService.class);
    private final CodeHasher hasher = new CodeHasher("test-pepper-0123456789-abcdefghijklmnop");
    private final AuthService service = new AuthService(codes, participants, hasher, tokens, new MutableClock(T0));

    private final Participant participant = new Participant(UUID.randomUUID(), false);
    private final String hash = hasher.hashParticipantCode("K7QFM2XP9DTA");

    @Test
    void validCodeRecordsConsentAndIssuesToken() {
        when(codes.findByCodeHashAndRevokedAtIsNull(hash))
                .thenReturn(Optional.of(new ParticipantCode(hash, participant.getParticipantId(), null)));
        when(participants.findById(participant.getParticipantId())).thenReturn(Optional.of(participant));
        IssuedToken token = new IssuedToken("t", OffsetDateTime.now());
        when(tokens.issue(participant.getParticipantId())).thenReturn(token);

        // Küçük harf, boşluk ve Crockford karışıklıkları aynı koda gider
        assertSame(token, service.login(" k7qf m2xp-9dta ", true));
        assertTrue(participant.isConsentGiven());
        assertEquals(OffsetDateTime.ofInstant(T0, ZoneOffset.UTC), participant.getConsentGivenAt());
    }

    @Test
    void unknownOrRevokedCodeIs401() {
        when(codes.findByCodeHashAndRevokedAtIsNull(any())).thenReturn(Optional.empty());
        assertThrows(InvalidCodeException.class, () -> service.login(CODE, true));
        verify(tokens, never()).issue(any());
    }

    @Test
    void malformedCodeIs401WithoutDbLookup() {
        assertThrows(InvalidCodeException.class, () -> service.login("P07", true));
        verifyNoInteractions(codes, tokens);
    }

    @Test
    void missingConsentIs400() {
        assertThrows(InvalidSessionRequestException.class, () -> service.login(CODE, false));
        assertThrows(InvalidSessionRequestException.class, () -> service.login(CODE, null));
        verifyNoInteractions(codes, tokens);
        assertFalse(participant.isConsentGiven());
    }
}

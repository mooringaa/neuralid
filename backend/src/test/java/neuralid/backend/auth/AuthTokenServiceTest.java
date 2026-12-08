package neuralid.backend.auth;

import neuralid.backend.db.AuthToken;
import neuralid.backend.db.AuthTokenRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthTokenServiceTest {

    private static final Instant T0 = Instant.parse("2026-12-08T10:00:00Z");
    private static final UUID PARTICIPANT = UUID.randomUUID();

    private final AuthTokenRepository repo = mock(AuthTokenRepository.class);
    private final MutableClock clock = new MutableClock(T0);
    private final AuthTokenService service = new AuthTokenService(repo, Duration.ofHours(2), clock);

    @Test
    void issueStoresOnlyHashAndCleansExpired() {
        IssuedToken issued = service.issue(PARTICIPANT);

        ArgumentCaptor<AuthToken> saved = ArgumentCaptor.forClass(AuthToken.class);
        verify(repo).save(saved.capture());
        verify(repo).deleteExpired(OffsetDateTime.ofInstant(T0, ZoneOffset.UTC));

        assertTrue(issued.token().matches("[A-Za-z0-9_-]{43}"));
        assertEquals(CodeHasher.hashToken(issued.token()), saved.getValue().getTokenHash());
        assertNotEquals(issued.token(), saved.getValue().getTokenHash());
        assertEquals(PARTICIPANT, saved.getValue().getParticipantId());
        assertEquals(OffsetDateTime.ofInstant(T0.plus(Duration.ofHours(2)), ZoneOffset.UTC), issued.expiresAt());
    }

    @Test
    void issuedTokensAreUnique() {
        assertNotEquals(service.issue(PARTICIPANT).token(), service.issue(PARTICIPANT).token());
    }

    @Test
    void authenticateAcceptsValidRejectsExpired() {
        OffsetDateTime expires = OffsetDateTime.ofInstant(T0.plusSeconds(60), ZoneOffset.UTC);
        when(repo.findById(CodeHasher.hashToken("tok")))
                .thenReturn(Optional.of(new AuthToken(CodeHasher.hashToken("tok"), PARTICIPANT, null, expires)));

        assertEquals(Optional.of(new ParticipantPrincipal(PARTICIPANT, expires)), service.authenticate("tok"));
        clock.advance(Duration.ofSeconds(60));
        assertEquals(Optional.empty(), service.authenticate("tok"), "tam bitiş anında geçersiz");
    }

    @Test
    void authenticateIgnoresUnknownBlankAndOversized() {
        when(repo.findById(any())).thenReturn(Optional.empty());
        assertEquals(Optional.empty(), service.authenticate("unknown"));
        assertEquals(Optional.empty(), service.authenticate(null));
        assertEquals(Optional.empty(), service.authenticate(" "));
        assertEquals(Optional.empty(), service.authenticate("x".repeat(65)));
        verify(repo, never()).findById(CodeHasher.hashToken("x".repeat(65)));
    }

    @Test
    void revokeDeletesByHash() {
        service.revoke("tok");
        verify(repo).deleteById(CodeHasher.hashToken("tok"));
        service.revoke(null); // sessizce yok sayılır
    }

    @Test
    void rejectsNonPositiveTtl() {
        assertThrows(IllegalArgumentException.class, () -> new AuthTokenService(repo, Duration.ZERO, clock));
    }
}

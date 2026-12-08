package neuralid.backend.auth;

import neuralid.backend.db.Participant;
import neuralid.backend.db.ParticipantCode;
import neuralid.backend.db.ParticipantCodeRepository;
import neuralid.backend.db.ParticipantRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ParticipantCodeServiceTest {

    private final ParticipantRepository participants = mock(ParticipantRepository.class);
    private final ParticipantCodeRepository codes = mock(ParticipantCodeRepository.class);
    private final AuthTokenService tokens = mock(AuthTokenService.class);
    private final CodeHasher hasher = new CodeHasher("test-pepper-0123456789-abcdefghijklmnop");
    private final ParticipantCodeService service = new ParticipantCodeService(
            participants, codes, hasher, tokens, new MutableClock(Instant.parse("2026-12-08T10:00:00Z")));

    @Test
    void issueCreatesParticipantsWithoutConsentAndStoresOnlyHash() {
        when(participants.save(any(Participant.class))).thenAnswer(inv -> inv.getArgument(0));

        List<ParticipantCodeService.IssuedCode> issued = service.issueForNewParticipants(3);

        assertEquals(3, issued.size());
        ArgumentCaptor<Participant> savedParticipants = ArgumentCaptor.forClass(Participant.class);
        verify(participants, times(3)).save(savedParticipants.capture());
        savedParticipants.getAllValues().forEach(p -> assertFalse(p.isConsentGiven()));

        ArgumentCaptor<ParticipantCode> savedCodes = ArgumentCaptor.forClass(ParticipantCode.class);
        verify(codes, times(3)).save(savedCodes.capture());
        for (int i = 0; i < 3; i++) {
            ParticipantCodeService.IssuedCode c = issued.get(i);
            ParticipantCode stored = savedCodes.getAllValues().get(i);
            assertEquals(c.participantId(), stored.getParticipantId());
            assertEquals(hasher.hashParticipantCode(ParticipantCodes.normalize(c.code())), stored.getCodeHash());
            assertFalse(stored.getCodeHash().contains(c.code().replace("-", "")));
        }
        assertEquals(3, issued.stream().map(ParticipantCodeService.IssuedCode::code).distinct().count());
    }

    @Test
    void issueRejectsNonPositiveCount() {
        assertThrows(IllegalArgumentException.class, () -> service.issueForNewParticipants(0));
    }

    @Test
    void revokeMarksCodeAndDropsLogins() {
        UUID pid = UUID.randomUUID();
        String hash = hasher.hashParticipantCode("K7QFM2XP9DTA");
        ParticipantCode code = new ParticipantCode(hash, pid, null);
        when(codes.findByCodeHashAndRevokedAtIsNull(hash)).thenReturn(Optional.of(code));

        assertEquals(Optional.of(pid), service.revoke("k7qf-m2xp-9dta"));
        assertNotNull(code.getRevokedAt());
        verify(tokens).revokeAll(pid);
    }

    @Test
    void revokeUnknownOrMalformedIsEmpty() {
        when(codes.findByCodeHashAndRevokedAtIsNull(any())).thenReturn(Optional.empty());
        assertTrue(service.revoke("K7QF-M2XP-9DTA").isEmpty());
        assertTrue(service.revoke("P07").isEmpty());
        verify(tokens, never()).revokeAll(any());
    }

    @Test
    void reissueRevokesOldBeforeInsertingNew() {
        UUID pid = UUID.randomUUID();
        ParticipantCode old = new ParticipantCode("old-hash", pid, null);
        when(participants.existsById(pid)).thenReturn(true);
        when(codes.findByParticipantIdAndRevokedAtIsNull(pid)).thenReturn(Optional.of(old));

        ParticipantCodeService.IssuedCode fresh = service.reissue(pid);

        assertEquals(pid, fresh.participantId());
        assertNotNull(old.getRevokedAt());
        InOrder order = inOrder(codes, tokens);
        order.verify(codes).flush();
        order.verify(tokens).revokeAll(pid);
        order.verify(codes).save(any(ParticipantCode.class));
    }

    @Test
    void reissueUnknownParticipantFails() {
        assertThrows(IllegalArgumentException.class, () -> service.reissue(UUID.randomUUID()));
        verify(codes, never()).save(any());
    }
}

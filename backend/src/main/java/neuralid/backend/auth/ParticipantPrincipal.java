package neuralid.backend.auth;

import java.time.OffsetDateTime;
import java.util.UUID;

// Giriş yapmış katılımcı. Controller'larda @AuthenticationPrincipal ile alınır.
public record ParticipantPrincipal(UUID participantId, OffsetDateTime tokenExpiresAt) {
}

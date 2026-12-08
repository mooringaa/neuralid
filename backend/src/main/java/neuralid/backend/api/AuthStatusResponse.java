package neuralid.backend.api;

import java.time.OffsetDateTime;

// login ve me cevabı. Katılımcı ID'si bilerek dönmez: frontend'in ona ihtiyacı yok.
public record AuthStatusResponse(OffsetDateTime expiresAt) {
}

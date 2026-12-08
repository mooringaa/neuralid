package neuralid.backend.auth;

import java.time.OffsetDateTime;

// Yeni verilen token. token yalnızca cookie'ye yazılır; DB'de hash'i durur.
public record IssuedToken(String token, OffsetDateTime expiresAt) {
}

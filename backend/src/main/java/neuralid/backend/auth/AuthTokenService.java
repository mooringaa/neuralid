package neuralid.backend.auth;

import neuralid.backend.db.AuthToken;
import neuralid.backend.db.AuthTokenRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

@Service
public class AuthTokenService {

    private static final int TOKEN_BYTES = 32;
    // Base64url 32 bayt = 43 karakter; bundan uzun bir cookie değeri hash'lenmeye değmez
    private static final int MAX_TOKEN_LENGTH = 64;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AuthTokenRepository repository;
    private final Duration ttl;
    private final Clock clock;

    public AuthTokenService(AuthTokenRepository repository,
                            @Value("${neuralid.auth.token-ttl:2h}") Duration ttl,
                            Clock clock) {
        if (ttl.isNegative() || ttl.isZero()) {
            throw new IllegalArgumentException("neuralid.auth.token-ttl must be positive");
        }
        this.repository = repository;
        this.ttl = ttl;
        this.clock = clock;
    }

    public Duration getTtl() {
        return ttl;
    }

    @Transactional
    public IssuedToken issue(UUID participantId) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        repository.deleteExpired(now); // süresi dolanları her girişte temizle; tablo küçük kalır

        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        OffsetDateTime expiresAt = now.plus(ttl);
        repository.save(new AuthToken(CodeHasher.hashToken(token), participantId, now, expiresAt));
        return new IssuedToken(token, expiresAt);
    }

    // Cookie'deki token geçerliyse katılımcı; yoksa, süresi dolmuşsa ya da bozuksa boş
    @Transactional(readOnly = true)
    public Optional<ParticipantPrincipal> authenticate(String token) {
        if (token == null || token.isBlank() || token.length() > MAX_TOKEN_LENGTH) {
            return Optional.empty();
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        return repository.findById(CodeHasher.hashToken(token))
                .filter(t -> t.getExpiresAt().isAfter(now))
                .map(t -> new ParticipantPrincipal(t.getParticipantId(), t.getExpiresAt()));
    }

    // Çıkış. Bilinmeyen token sessizce yok sayılır.
    @Transactional
    public void revoke(String token) {
        if (token == null || token.isBlank() || token.length() > MAX_TOKEN_LENGTH) {
            return;
        }
        repository.deleteById(CodeHasher.hashToken(token));
    }

    // Kod iptal edildiğinde katılımcının bütün açık oturumları düşer
    @Transactional
    public void revokeAll(UUID participantId) {
        repository.deleteByParticipantId(participantId);
    }
}

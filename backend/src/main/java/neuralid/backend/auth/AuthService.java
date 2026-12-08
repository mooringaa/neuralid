package neuralid.backend.auth;

import neuralid.backend.db.Participant;
import neuralid.backend.db.ParticipantCode;
import neuralid.backend.db.ParticipantCodeRepository;
import neuralid.backend.db.ParticipantRepository;
import neuralid.backend.service.InvalidSessionRequestException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;

@Service
public class AuthService {

    private final ParticipantCodeRepository codeRepository;
    private final ParticipantRepository participantRepository;
    private final CodeHasher hasher;
    private final AuthTokenService tokenService;
    private final Clock clock;

    public AuthService(ParticipantCodeRepository codeRepository,
                       ParticipantRepository participantRepository,
                       CodeHasher hasher,
                       AuthTokenService tokenService,
                       Clock clock) {
        this.codeRepository = codeRepository;
        this.participantRepository = participantRepository;
        this.hasher = hasher;
        this.tokenService = tokenService;
        this.clock = clock;
    }

    /**
     * Kod + onay ile giriş. Kod geçerliyse katılımcının onayı kaydedilir ve yeni token verilir.
     * Yanlış, bozuk ya da iptal edilmiş kod aynı hatayı verir (hangisi olduğu söylenmez).
     */
    @Transactional
    public IssuedToken login(String rawCode, Boolean consentGiven) {
        if (!Boolean.TRUE.equals(consentGiven)) {
            throw new InvalidSessionRequestException("consentGiven must be true");
        }
        String normalized = ParticipantCodes.normalize(rawCode);
        if (normalized == null) {
            throw new InvalidCodeException();
        }
        ParticipantCode code = codeRepository
                .findByCodeHashAndRevokedAtIsNull(hasher.hashParticipantCode(normalized))
                .orElseThrow(InvalidCodeException::new);
        Participant participant = participantRepository.findById(code.getParticipantId())
                .orElseThrow(InvalidCodeException::new);

        participant.giveConsent(OffsetDateTime.now(clock)); // dirty checking ile güncellenir
        return tokenService.issue(participant.getParticipantId());
    }
}

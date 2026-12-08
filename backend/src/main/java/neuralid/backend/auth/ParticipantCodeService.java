package neuralid.backend.auth;

import neuralid.backend.db.Participant;
import neuralid.backend.db.ParticipantCode;
import neuralid.backend.db.ParticipantCodeRepository;
import neuralid.backend.db.ParticipantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Araştırmacı tarafı: katılımcı ve kod üretimi, iptal, yeniden verme. Kodun düz hâli yalnızca
 * üretildiği anda dönülür; araştırmacı katılımcıya verir, sistemde saklanmaz.
 */
@Service
public class ParticipantCodeService {

    public record IssuedCode(UUID participantId, String code) {
    }

    private final ParticipantRepository participantRepository;
    private final ParticipantCodeRepository codeRepository;
    private final CodeHasher hasher;
    private final AuthTokenService tokenService;
    private final Clock clock;

    public ParticipantCodeService(ParticipantRepository participantRepository,
                                  ParticipantCodeRepository codeRepository,
                                  CodeHasher hasher,
                                  AuthTokenService tokenService,
                                  Clock clock) {
        this.participantRepository = participantRepository;
        this.codeRepository = codeRepository;
        this.hasher = hasher;
        this.tokenService = tokenService;
        this.clock = clock;
    }

    // count yeni katılımcı (rastgele UUID, henüz onay yok) ve her birine bir kod. Hepsi ya da hiçbiri.
    @Transactional
    public List<IssuedCode> issueForNewParticipants(int count) {
        if (count < 1) {
            throw new IllegalArgumentException("count must be at least 1");
        }
        List<IssuedCode> issued = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            Participant participant = participantRepository.save(new Participant(UUID.randomUUID(), false));
            issued.add(new IssuedCode(participant.getParticipantId(), newCode(participant.getParticipantId())));
        }
        return issued;
    }

    // Kodu iptal eder ve katılımcının açık girişlerini düşürür. Kod bilinmiyorsa ya da zaten
    // iptal edilmişse boş döner.
    @Transactional
    public Optional<UUID> revoke(String rawCode) {
        String normalized = ParticipantCodes.normalize(rawCode);
        if (normalized == null) {
            return Optional.empty();
        }
        return codeRepository.findByCodeHashAndRevokedAtIsNull(hasher.hashParticipantCode(normalized))
                .map(code -> {
                    code.revoke(OffsetDateTime.now(clock));
                    tokenService.revokeAll(code.getParticipantId());
                    return code.getParticipantId();
                });
    }

    // Kaybolan kod: varsa geçerli kodu iptal eder, açık girişleri düşürür ve aynı katılımcıya
    // yeni kod verir. Katılımcının önceki oturumları ona bağlı kalır.
    @Transactional
    public IssuedCode reissue(UUID participantId) {
        if (!participantRepository.existsById(participantId)) {
            throw new IllegalArgumentException("Unknown participant: " + participantId);
        }
        codeRepository.findByParticipantIdAndRevokedAtIsNull(participantId).ifPresent(old -> {
            old.revoke(OffsetDateTime.now(clock));
            // Hibernate insert'leri update'lerden önce yazar; iptal önce DB'ye inmezse yeni kod
            // "katılımcı başına tek geçerli kod" indeksine takılır.
            codeRepository.flush();
        });
        tokenService.revokeAll(participantId);
        return new IssuedCode(participantId, newCode(participantId));
    }

    private String newCode(UUID participantId) {
        String code = ParticipantCodes.generate();
        String hash = hasher.hashParticipantCode(ParticipantCodes.normalize(code));
        codeRepository.save(new ParticipantCode(hash, participantId, OffsetDateTime.now(clock)));
        return code;
    }
}

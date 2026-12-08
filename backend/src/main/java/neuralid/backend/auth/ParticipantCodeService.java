package neuralid.backend.auth;

import neuralid.backend.db.Participant;
import neuralid.backend.db.ParticipantCode;
import neuralid.backend.db.ParticipantCodeRepository;
import neuralid.backend.db.ParticipantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Araştırmacı tarafı: katılımcı ve kod üretimi. Kodun düz hâli yalnızca bu metodun dönüşünde
 * bir kez görülür; araştırmacı katılımcıya verir, sistemde saklanmaz.
 */
@Service
public class ParticipantCodeService {

    public record IssuedCode(UUID participantId, String code) {
    }

    private final ParticipantRepository participantRepository;
    private final ParticipantCodeRepository codeRepository;
    private final CodeHasher hasher;
    private final Clock clock;

    public ParticipantCodeService(ParticipantRepository participantRepository,
                                  ParticipantCodeRepository codeRepository,
                                  CodeHasher hasher,
                                  Clock clock) {
        this.participantRepository = participantRepository;
        this.codeRepository = codeRepository;
        this.hasher = hasher;
        this.clock = clock;
    }

    // Yeni katılımcı (rastgele UUID, henüz onay yok) ve ona ait kod
    @Transactional
    public IssuedCode issueForNewParticipant() {
        Participant participant = participantRepository.save(new Participant(UUID.randomUUID(), false));
        return new IssuedCode(participant.getParticipantId(), newCode(participant.getParticipantId()));
    }

    private String newCode(UUID participantId) {
        String code = ParticipantCodes.generate();
        String hash = hasher.hashParticipantCode(ParticipantCodes.normalize(code));
        codeRepository.save(new ParticipantCode(hash, participantId, OffsetDateTime.now(clock)));
        return code;
    }
}

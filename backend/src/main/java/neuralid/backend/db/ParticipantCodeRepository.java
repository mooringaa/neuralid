package neuralid.backend.db;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ParticipantCodeRepository extends JpaRepository<ParticipantCode, String> {

    // Yalnızca iptal edilmemiş kod giriş sağlar
    Optional<ParticipantCode> findByCodeHashAndRevokedAtIsNull(String codeHash);

    // Katılımcının geçerli kodu (DB'de en fazla bir tane: uq_participant_code_active)
    Optional<ParticipantCode> findByParticipantIdAndRevokedAtIsNull(UUID participantId);
}

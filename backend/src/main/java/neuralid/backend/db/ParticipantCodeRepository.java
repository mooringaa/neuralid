package neuralid.backend.db;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ParticipantCodeRepository extends JpaRepository<ParticipantCode, String> {

    // Yalnızca iptal edilmemiş kod giriş sağlar
    Optional<ParticipantCode> findByCodeHashAndRevokedAtIsNull(String codeHash);
}

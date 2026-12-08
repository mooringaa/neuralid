package neuralid.backend.db;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.UUID;

public interface AuthTokenRepository extends JpaRepository<AuthToken, String> {

    @Modifying
    @Query("delete from AuthToken t where t.expiresAt < :now")
    int deleteExpired(@Param("now") OffsetDateTime now);

    // Kod iptal edildiğinde katılımcının açık oturumlarını düşürmek için
    @Modifying
    @Query("delete from AuthToken t where t.participantId = :participantId")
    int deleteByParticipantId(@Param("participantId") UUID participantId);
}

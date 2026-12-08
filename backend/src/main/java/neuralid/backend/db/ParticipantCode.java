package neuralid.backend.db;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;
import java.util.UUID;

// Araştırmacının katılımcıya verdiği gizli kod. Kodun kendisi değil, HMAC'i saklanır.
@Entity
@Table(name = "participant_code")
public class ParticipantCode {

    @Id
    @Column(name = "code_hash", length = 64)
    private String codeHash;

    @Column(name = "participant_id", nullable = false)
    private UUID participantId;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "revoked_at")
    private OffsetDateTime revokedAt;

    protected ParticipantCode() {
        // JPA için gerekli boş constructor
    }

    public ParticipantCode(String codeHash, UUID participantId, OffsetDateTime createdAt) {
        this.codeHash = codeHash;
        this.participantId = participantId;
        this.createdAt = createdAt;
    }

    public String getCodeHash() { return codeHash; }
    public UUID getParticipantId() { return participantId; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getRevokedAt() { return revokedAt; }

    public void revoke(OffsetDateTime at) {
        if (revokedAt == null) {
            revokedAt = at;
        }
    }
}

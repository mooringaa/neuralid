package neuralid.backend.service;

import neuralid.backend.db.TaskSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;

/**
 * Oturum sahipliği kontrolü. Başkasının oturumu "yok" sayılır (404): 403 dönseydik tahmin edilen
 * bir sessionId'nin var olduğunu doğrulamış olurduk. Ayrım yalnızca logda görünür.
 */
public final class SessionOwnership {

    private static final Logger log = LoggerFactory.getLogger(SessionOwnership.class);

    private SessionOwnership() {
    }

    public static TaskSession requireOwner(TaskSession session, UUID participantId) {
        UUID owner = session.getParticipant().getParticipantId();
        if (!owner.equals(participantId)) {
            log.warn("Participant {} tried to access session {} owned by another participant",
                    participantId, session.getSessionId());
            throw new SessionNotFoundException(session.getSessionId());
        }
        return session;
    }
}

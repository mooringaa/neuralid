package neuralid.backend.service;

import neuralid.backend.db.Participant;
import neuralid.backend.db.ParticipantRepository;
import neuralid.backend.db.SessionStatus;
import neuralid.backend.db.Task;
import neuralid.backend.db.TaskRepository;
import neuralid.backend.db.TaskSession;
import neuralid.backend.db.TaskSessionRepository;
import neuralid.backend.db.TaskType;
import neuralid.backend.service.extraction.SessionSubmittedEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.UUID;

@Service
public class SessionService {

    private final TaskRepository taskRepository;
    private final ParticipantRepository participantRepository;
    private final TaskSessionRepository taskSessionRepository;
    private final ApplicationEventPublisher eventPublisher;

    public SessionService(TaskRepository taskRepository,
                          ParticipantRepository participantRepository,
                          TaskSessionRepository taskSessionRepository,
                          ApplicationEventPublisher eventPublisher) {
        this.taskRepository = taskRepository;
        this.participantRepository = participantRepository;
        this.taskSessionRepository = taskSessionRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public TaskSession startSession(UUID participantId, UUID taskId) {
        // 1. İstek kontrolü (DB'ye gitmeden önce). participantId giriş cookie'sinden gelir.
        if (participantId == null || taskId == null) {
            throw new InvalidSessionRequestException("participant and taskID are required");
        }

        // 2. Görev var mı? Yoksa 404
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new TaskNotFoundException(taskId));

        // 3. Katılımcı kod üretilirken oluşturulur; burada artık kendiliğinden oluşturulmaz.
        // Onay girişte kaydedilir; onaysız katılımcı oturum açamaz.
        Participant participant = participantRepository.findById(participantId)
                .orElseThrow(() -> new InvalidSessionRequestException("Unknown participant"));
        if (!participant.isConsentGiven()) {
            throw new InvalidSessionRequestException("Consent has not been given");
        }

        // 4. Yeni oturumu STARTED olarak aç ve kaydet
        return taskSessionRepository.save(new TaskSession(participant, task));
    }

    @Transactional
    public void submitAnswer(UUID participantId, UUID sessionId, String answer) {
        // 1. Oturum var mı ve bu katılımcının mı? Değilse 404
        TaskSession session = ownedSessionForUpdate(participantId, sessionId);

        // 2. Sadece açık (STARTED) oturuma cevap verilebilir, değilse 409
        if (session.getStatus() != SessionStatus.STARTED) {
            throw new SessionNotActiveException(sessionId, session.getStatus());
        }

        // 3. Cevabı değerlendir
        boolean correct = isCorrect(session.getTask(), answer);

        // 4. Oturumu kapat; transaction sonunda JPA dirty checking ile güncellenir
        session.setFinalAnswer(answer);
        session.setCorrect(correct);
        session.setSubmittedAt(OffsetDateTime.now());
        session.setStatus(SessionStatus.SUBMITTED);

        // 5. Feature extraction'ı tetikle. Dinleyici AFTER_COMMIT + @Async çalışır:
        // commit başarısız olursa hiç çalışmaz, başarılıysa bu isteği bekletmez.
        eventPublisher.publishEvent(new SessionSubmittedEvent(sessionId));
    }

    // TYPING: metinle birebir eşleşme (büyük/küçük harf ve noktalama önemli; yalnızca baş/son boşluk
    // önemsiz). Diğer tipler: boşluk ve büyük/küçük harf önemsiz.
    static boolean isCorrect(Task task, String answer) {
        String expected = task.getCorrectAnswer().trim();
        String given = answer.trim();
        return task.getTaskType() == TaskType.TYPING ? given.equals(expected) : given.equalsIgnoreCase(expected);
    }

    @Transactional
    public void abandonSession(UUID participantId, UUID sessionId) {
        // 1. Satırı kilitle: eşzamanlı submit ile yarışırsa biri diğerini bekler.
        // Başkasının oturumu 404.
        TaskSession session = ownedSessionForUpdate(participantId, sessionId);

        // 2. Sadece STARTED oturum bırakılabilir. Zaten ABANDONED ise tekrar istek
        // (ör. zaman aşımı sonrası yeniden deneme) sessizce kabul edilir.
        // SUBMITTED/PROCESSED/FAILED ise 409.
        switch (session.getStatus()) {
            case STARTED -> session.setStatus(SessionStatus.ABANDONED);
            case ABANDONED -> { /* idempotent */ }
            default -> throw new SessionNotActiveException(sessionId, session.getStatus());
        }
    }

    private TaskSession ownedSessionForUpdate(UUID participantId, UUID sessionId) {
        TaskSession session = taskSessionRepository.findByIdForUpdate(sessionId)
                .orElseThrow(() -> new SessionNotFoundException(sessionId));
        return SessionOwnership.requireOwner(session, participantId);
    }
}

package neuralid.backend.service;

import neuralid.backend.db.InteractionEventRepository;
import neuralid.backend.db.Participant;
import neuralid.backend.db.ParticipantRepository;
import neuralid.backend.db.SessionStatus;
import neuralid.backend.db.Task;
import neuralid.backend.db.TaskRepository;
import neuralid.backend.db.TaskSession;
import neuralid.backend.db.TaskSessionRepository;
import neuralid.backend.db.TaskType;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SessionOwnershipTest {

    private static final UUID SESSION = UUID.randomUUID();

    private final Participant owner = new Participant(UUID.randomUUID(), true);
    private final UUID stranger = UUID.randomUUID();

    private final TaskSessionRepository sessions = mock(TaskSessionRepository.class);
    private final InteractionEventRepository events = mock(InteractionEventRepository.class);
    private final ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);

    private final SessionService sessionService = new SessionService(
            mock(TaskRepository.class), mock(ParticipantRepository.class), sessions, publisher);
    private final LogIngestionService logService = new LogIngestionService(sessions, events);

    private TaskSession givenSession() {
        Task task = mock(Task.class);
        when(task.getTaskType()).thenReturn(TaskType.MATH);
        when(task.getCorrectAnswer()).thenReturn("65");
        TaskSession session = new TaskSession(owner, task);
        when(sessions.findByIdForUpdate(SESSION)).thenReturn(Optional.of(session));
        when(sessions.findById(SESSION)).thenReturn(Optional.of(session));
        return session;
    }

    @Test
    void ownerCanSubmit() {
        TaskSession session = givenSession();
        sessionService.submitAnswer(owner.getParticipantId(), SESSION, "65");
        assertEquals(SessionStatus.SUBMITTED, session.getStatus());
        verify(publisher).publishEvent(any(Object.class));
    }

    @Test
    void strangerSubmitIs404AndChangesNothing() {
        TaskSession session = givenSession();
        assertThrows(SessionNotFoundException.class, () -> sessionService.submitAnswer(stranger, SESSION, "65"));
        assertEquals(SessionStatus.STARTED, session.getStatus());
        verifyNoInteractions(publisher);
    }

    @Test
    void strangerAbandonIs404AndChangesNothing() {
        TaskSession session = givenSession();
        assertThrows(SessionNotFoundException.class, () -> sessionService.abandonSession(stranger, SESSION));
        assertEquals(SessionStatus.STARTED, session.getStatus());
    }

    @Test
    void ownerCanAbandon() {
        TaskSession session = givenSession();
        sessionService.abandonSession(owner.getParticipantId(), SESSION);
        assertEquals(SessionStatus.ABANDONED, session.getStatus());
    }

    @Test
    void strangerLogsAre404AndNotStored() {
        givenSession();
        assertThrows(SessionNotFoundException.class, () -> logService.ingest(stranger, SESSION, List.of()));
        verify(events, never()).insertIgnoringDuplicates(any(), any());
    }

    @Test
    void ownerLogsAreStored() {
        givenSession();
        logService.ingest(owner.getParticipantId(), SESSION, List.of());
        verify(events).insertIgnoringDuplicates(SESSION, List.of());
    }

    @Test
    void unknownSessionIs404() {
        when(sessions.findByIdForUpdate(any())).thenReturn(Optional.empty());
        assertThrows(SessionNotFoundException.class,
                () -> sessionService.submitAnswer(owner.getParticipantId(), UUID.randomUUID(), "x"));
    }
}

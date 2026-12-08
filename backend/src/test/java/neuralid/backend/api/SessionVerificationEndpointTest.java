package neuralid.backend.api;

import jakarta.servlet.http.Cookie;
import neuralid.backend.auth.AuthCookies;
import neuralid.backend.auth.AuthTokenService;
import neuralid.backend.auth.ParticipantPrincipal;
import neuralid.backend.config.SecurityConfig;
import neuralid.backend.db.SessionVerification;
import neuralid.backend.db.TaskSession;
import neuralid.backend.db.TaskType;
import neuralid.backend.service.SessionService;
import neuralid.backend.service.verification.VerificationNotFoundException;
import neuralid.backend.service.verification.VerificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SessionController.class)
@Import(SecurityConfig.class)
class SessionVerificationEndpointTest {

    private static final UUID PARTICIPANT = UUID.randomUUID();
    private static final Cookie AUTH = new Cookie(AuthCookies.NAME, "valid-token");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SessionService sessionService;

    @MockitoBean
    private VerificationService verificationService;

    @MockitoBean
    private AuthTokenService tokenService;

    @BeforeEach
    void validCookie() {
        when(tokenService.authenticate("valid-token"))
                .thenReturn(Optional.of(new ParticipantPrincipal(PARTICIPANT, OffsetDateTime.now().plusHours(1))));
        when(tokenService.authenticate("expired-token")).thenReturn(Optional.empty());
    }

    @Test
    void returns404InErrorFormatWhenNotVerifiedYet() throws Exception {
        UUID id = UUID.randomUUID();
        when(verificationService.getVerification(PARTICIPANT, id)).thenThrow(new VerificationNotFoundException(id));

        mockMvc.perform(get("/api/v1/sessions/{id}/verification", id).cookie(AUTH))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Verification not available for session: " + id));
    }

    @Test
    void returnsEnrollingWithNullScore() throws Exception {
        UUID id = UUID.randomUUID();
        when(verificationService.getVerification(PARTICIPANT, id))
                .thenReturn(SessionVerification.enrolling(id, UUID.randomUUID(), TaskType.LOGIC, 2));
        when(verificationService.getEnrollSessions()).thenReturn(3);

        mockMvc.perform(get("/api/v1/sessions/{id}/verification", id).cookie(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ENROLLING"))
                .andExpect(jsonPath("$.enrolledCount").value(2))
                .andExpect(jsonPath("$.requiredSessions").value(3))
                .andExpect(jsonPath("$.score").isEmpty())
                .andExpect(jsonPath("$.threshold").isEmpty());
    }

    @Test
    void returnsVerifiedResult() throws Exception {
        UUID id = UUID.randomUUID();
        when(verificationService.getVerification(PARTICIPANT, id))
                .thenReturn(SessionVerification.verified(id, UUID.randomUUID(), TaskType.MATH, 3, 1.25, 3.0));
        when(verificationService.getEnrollSessions()).thenReturn(3);

        mockMvc.perform(get("/api/v1/sessions/{id}/verification", id).cookie(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.enrolledCount").value(3))
                .andExpect(jsonPath("$.score").value(1.25))
                .andExpect(jsonPath("$.threshold").value(3.0));
    }

    @Test
    void invalidUuidIs400() throws Exception {
        mockMvc.perform(get("/api/v1/sessions/not-a-uuid/verification").cookie(AUTH))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void withoutCookieIs401InErrorFormat() throws Exception {
        mockMvc.perform(get("/api/v1/sessions/{id}/verification", UUID.randomUUID()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.message").value("Authentication required"));
        verifyNoInteractions(verificationService);
    }

    @Test
    void expiredOrUnknownCookieIs401() throws Exception {
        mockMvc.perform(get("/api/v1/sessions/{id}/verification", UUID.randomUUID())
                        .cookie(new Cookie(AuthCookies.NAME, "expired-token")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void startSessionUsesCookieParticipantNotBody() throws Exception {
        UUID task = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        TaskSession session = mock(TaskSession.class);
        when(session.getSessionId()).thenReturn(UUID.randomUUID());
        when(sessionService.startSession(eq(PARTICIPANT), eq(task))).thenReturn(session);

        // Eski frontend'in gönderdiği userID yok sayılır; başkası adına oturum açılamaz
        mockMvc.perform(post("/api/v1/sessions/start").cookie(AUTH)
                .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userID\":\"" + other + "\",\"taskID\":\"" + task + "\",\"consentGiven\":true}"))
                .andExpect(status().isCreated());
        verify(sessionService).startSession(PARTICIPANT, task);
    }

    @Test
    void startSessionWithoutTaskIs400() throws Exception {
        mockMvc.perform(post("/api/v1/sessions/start").cookie(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void startSessionWithoutCookieIs401() throws Exception {
        mockMvc.perform(post("/api/v1/sessions/start")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"taskID\":\"" + UUID.randomUUID() + "\"}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(sessionService);
    }

    @Test
    void submitAndAbandonPassCookieParticipant() throws Exception {
        UUID session = UUID.randomUUID();
        mockMvc.perform(post("/api/v1/sessions/submit").cookie(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionID\":\"" + session + "\",\"finalAnswer\":\"42\"}"))
                .andExpect(status().isOk());
        verify(sessionService).submitAnswer(PARTICIPANT, session, "42");

        mockMvc.perform(post("/api/v1/sessions/{id}/abandon", session).cookie(AUTH))
                .andExpect(status().isNoContent());
        verify(sessionService).abandonSession(PARTICIPANT, session);
    }
}

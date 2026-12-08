package neuralid.backend.api;

import jakarta.servlet.http.Cookie;
import neuralid.backend.auth.AuthCookies;
import neuralid.backend.auth.AuthService;
import neuralid.backend.auth.AuthTokenService;
import neuralid.backend.auth.InvalidCodeException;
import neuralid.backend.auth.IssuedToken;
import neuralid.backend.auth.LoginRateLimiter;
import neuralid.backend.auth.ParticipantPrincipal;
import neuralid.backend.config.SecurityConfig;
import neuralid.backend.service.InvalidSessionRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, AuthCookies.class})
class AuthControllerTest {

    private static final String BODY = "{\"code\":\"K7QF-M2XP-9DTA\",\"consentGiven\":true}";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private AuthTokenService tokenService;

    @MockitoBean
    private LoginRateLimiter rateLimiter;

    @BeforeEach
    void defaults() {
        when(rateLimiter.tryAcquire(anyString())).thenReturn(true);
        when(tokenService.getTtl()).thenReturn(Duration.ofHours(2));
    }

    @Test
    void loginSetsHardenedCookieAndDoesNotLeakToken() throws Exception {
        when(authService.login("K7QF-M2XP-9DTA", true))
                .thenReturn(new IssuedToken("secret-token", OffsetDateTime.parse("2026-12-08T12:00:00Z")));

        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(header().string("Set-Cookie", allOf(
                        containsString(AuthCookies.NAME + "=secret-token"),
                        containsString("HttpOnly"),
                        containsString("Secure"),
                        containsString("SameSite=Strict"),
                        containsString("Path=/api"),
                        containsString("Max-Age=7200"))))
                .andExpect(jsonPath("$.expiresAt").exists())
                .andExpect(jsonPath("$.token").doesNotExist())
                .andExpect(jsonPath("$.participantId").doesNotExist());
    }

    @Test
    void invalidCodeIs401WithoutCookie() throws Exception {
        when(authService.login(anyString(), any())).thenThrow(new InvalidCodeException());

        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("Set-Cookie"))
                .andExpect(jsonPath("$.message").value("Invalid participant code"));
    }

    @Test
    void missingConsentIs400() throws Exception {
        when(authService.login(anyString(), any())).thenThrow(new InvalidSessionRequestException("consentGiven must be true"));

        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"K7QF-M2XP-9DTA\",\"consentGiven\":false}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void blankCodeIs400BeforeService() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"\",\"consentGiven\":true}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(authService);
    }

    @Test
    void rateLimitedIs429BeforeCheckingCode() throws Exception {
        when(rateLimiter.tryAcquire(anyString())).thenReturn(false);

        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "60"));
        verifyNoInteractions(authService);
    }

    @Test
    void logoutRevokesTokenAndClearsCookieEvenWithoutAuth() throws Exception {
        mockMvc.perform(post("/api/v1/auth/logout").cookie(new Cookie(AuthCookies.NAME, "old-token")))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Set-Cookie", allOf(
                        containsString(AuthCookies.NAME + "="),
                        containsString("Max-Age=0"),
                        not(containsString("old-token")))));
        verify(tokenService).revoke("old-token");
    }

    @Test
    void meReturnsExpiryWhenLoggedIn() throws Exception {
        when(tokenService.authenticate("tok")).thenReturn(Optional.of(
                new ParticipantPrincipal(UUID.randomUUID(), OffsetDateTime.parse("2026-12-08T12:00:00Z"))));

        mockMvc.perform(get("/api/v1/auth/me").cookie(new Cookie(AuthCookies.NAME, "tok")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expiresAt").exists())
                .andExpect(jsonPath("$.participantId").doesNotExist());
    }

    @Test
    void meWithoutCookieIs401() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized());
    }
}

package neuralid.backend.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import neuralid.backend.auth.AuthCookies;
import neuralid.backend.auth.AuthService;
import neuralid.backend.auth.AuthTokenService;
import neuralid.backend.auth.IssuedToken;
import neuralid.backend.auth.LoginRateLimiter;
import neuralid.backend.auth.ParticipantPrincipal;
import neuralid.backend.auth.TooManyLoginAttemptsException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final AuthTokenService tokenService;
    private final AuthCookies cookies;
    private final LoginRateLimiter rateLimiter;

    public AuthController(AuthService authService, AuthTokenService tokenService,
                          AuthCookies cookies, LoginRateLimiter rateLimiter) {
        this.authService = authService;
        this.tokenService = tokenService;
        this.cookies = cookies;
        this.rateLimiter = rateLimiter;
    }

    // 200 + cookie | 400 onay yok / bozuk gövde | 401 kod geçersiz | 429 çok deneme
    @PostMapping("/login")
    public ResponseEntity<AuthStatusResponse> login(@Valid @RequestBody LoginRequest request,
                                                    HttpServletRequest http) {
        // Ters proxy arkasında gerçek IP için server.forward-headers-strategy ayarlanmalı
        if (!rateLimiter.tryAcquire(http.getRemoteAddr())) {
            throw new TooManyLoginAttemptsException();
        }
        IssuedToken token = authService.login(request.code(), request.consentGiven());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookies.issue(token.token(), tokenService.getTtl()).toString())
                .body(new AuthStatusResponse(token.expiresAt()));
    }

    // Token'ı DB'den siler ve cookie'yi temizler. Cookie yoksa ya da süresi dolmuşsa da 204.
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest http) {
        tokenService.revoke(AuthCookies.read(http));
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookies.clear().toString())
                .build();
    }

    // Giriş yapılmış mı? Sayfa yenilendiğinde frontend bunu sorar. Değilse 401 (Security).
    @GetMapping("/me")
    public AuthStatusResponse me(@AuthenticationPrincipal ParticipantPrincipal principal) {
        return new AuthStatusResponse(principal.tokenExpiresAt());
    }
}

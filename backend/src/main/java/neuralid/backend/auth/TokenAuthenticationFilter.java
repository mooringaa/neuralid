package neuralid.backend.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Cookie'deki token geçerliyse isteğin kimliğini kurar. Geçersizse hiçbir şey yapmaz: korumalı
 * endpoint'ler Spring Security tarafından 401'e çevrilir, açık olanlar normal çalışır.
 * <p>
 * Bilerek @Component değil: öyle olsaydı Spring Boot onu servlet filtresi olarak da kaydeder ve
 * her istekte iki kez çalışırdı. SecurityConfig içinde zincire eklenir.
 */
public class TokenAuthenticationFilter extends OncePerRequestFilter {

    private final AuthTokenService tokenService;

    public TokenAuthenticationFilter(AuthTokenService tokenService) {
        this.tokenService = tokenService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String token = AuthCookies.read(request);
        if (token != null) {
            tokenService.authenticate(token).ifPresent(principal -> {
                SecurityContext context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(new ParticipantAuthentication(principal));
                SecurityContextHolder.setContext(context);
            });
        }
        chain.doFilter(request, response);
    }
}

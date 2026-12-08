package neuralid.backend.config;

import jakarta.servlet.http.HttpServletResponse;
import neuralid.backend.auth.AuthTokenService;
import neuralid.backend.auth.TokenAuthenticationFilter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Kimlik: HttpOnly cookie'deki rastgele token (TokenAuthenticationFilter). Spring'in kendi
 * form login, HTTP basic, logout ve HttpSession mekanizmaları kapalı.
 * <p>
 * CSRF token'ı kapalı, çünkü: cookie SameSite=Strict (başka siteden gelen isteğe eklenmez) ve
 * veri değiştiren endpoint'ler JSON gövde ister; başka bir sitenin formu application/json
 * gönderemez, fetch ile gönderirse de CORS preflight'ı geçemez (CORS açık değil).
 */
// Web dışı çalıştırmada (araştırmacı komutları, ResearcherCommands) yüklenmez
@Configuration
@EnableWebSecurity
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, AuthTokenService tokenService) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // Giriş ve çıkış: çıkış süresi dolmuş cookie ile de çalışmalı
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/login", "/api/v1/auth/logout").permitAll()
                        // Giriş öncesi gösterilen görevler (onay ekranındaki kod girişi görevi dahil)
                        .requestMatchers(HttpMethod.GET, "/api/v1/tasks", "/api/v1/tasks/code-entry").permitAll()
                        .requestMatchers("/error").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((req, res, ex) ->
                                writeError(res, HttpStatus.UNAUTHORIZED, "Authentication required"))
                        .accessDeniedHandler((req, res, ex) ->
                                writeError(res, HttpStatus.FORBIDDEN, "Access denied")))
                .addFilterBefore(new TokenAuthenticationFilter(tokenService), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    // GlobalExceptionHandler ile aynı gövde: {status, error, message}. Mesajlar sabit, kaçış gerekmez.
    private static void writeError(HttpServletResponse res, HttpStatus status, String message) throws IOException {
        res.setStatus(status.value());
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.setCharacterEncoding(StandardCharsets.UTF_8.name());
        res.getWriter().write("{\"status\":" + status.value()
                + ",\"error\":\"" + status.getReasonPhrase()
                + "\",\"message\":\"" + message + "\"}");
    }
}

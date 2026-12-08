package neuralid.backend.auth;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Giriş cookie'si: HttpOnly (JavaScript okuyamaz), SameSite=Strict (başka siteden gelen
 * isteklere eklenmez; CSRF'e karşı asıl koruma), Path=/api, production'da Secure.
 */
@Component
public class AuthCookies {

    public static final String NAME = "NEURALID_SESSION";
    private static final String PATH = "/api";

    private final boolean secure;

    public AuthCookies(@Value("${neuralid.auth.cookie-secure:true}") boolean secure) {
        this.secure = secure;
    }

    public ResponseCookie issue(String token, Duration maxAge) {
        return base(token).maxAge(maxAge).build();
    }

    public ResponseCookie clear() {
        return base("").maxAge(Duration.ZERO).build();
    }

    private ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Strict")
                .path(PATH);
    }

    public static String read(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie c : cookies) {
            if (NAME.equals(c.getName())) {
                return c.getValue();
            }
        }
        return null;
    }
}

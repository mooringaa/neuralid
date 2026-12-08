package neuralid.backend.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Kodlar ve token'lar için hash'ler (hex, 64 karakter).
 * <ul>
 *   <li>Kod: HMAC-SHA256, anahtar sunucuda ({@code neuralid.auth.code-pepper}). Kodlar rastgele ve
 *       ~60 bit olduğu için yavaş hash (bcrypt/Argon2) gerekmez; anahtar sayesinde DB sızsa bile
 *       hash'lerden kod denenemez. Tuzsuz olduğu için hash ile doğrudan aranabilir.</li>
 *   <li>Token: düz SHA-256. Token 256 bit rastgele; anahtara gerek yok.</li>
 * </ul>
 */
@Component
public class CodeHasher {

    static final int MIN_PEPPER_LENGTH = 32;
    private static final String HMAC = "HmacSHA256";

    private final SecretKeySpec key;

    public CodeHasher(@Value("${neuralid.auth.code-pepper:}") String pepper) {
        if (pepper == null || pepper.length() < MIN_PEPPER_LENGTH) {
            throw new IllegalStateException(
                    "neuralid.auth.code-pepper (NEURALID_CODE_PEPPER) must be at least " + MIN_PEPPER_LENGTH
                            + " characters; generate one with: openssl rand -base64 32");
        }
        this.key = new SecretKeySpec(pepper.getBytes(StandardCharsets.UTF_8), HMAC);
    }

    // normalizedCode: ParticipantCodes.normalize çıktısı
    public String hashParticipantCode(String normalizedCode) {
        try {
            Mac mac = Mac.getInstance(HMAC); // Mac thread-safe değil, her çağrıda yenisi
            mac.init(key);
            return HexFormat.of().formatHex(mac.doFinal(normalizedCode.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 unavailable", e);
        }
    }

    public static String hashToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}

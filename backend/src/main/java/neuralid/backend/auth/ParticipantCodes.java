package neuralid.backend.auth;

import java.security.SecureRandom;
import java.util.Locale;

/**
 * Katılımcı kodu formatı: 12 karakter Crockford base32 (~60 bit), okunsun diye
 * {@code XXXX-XXXX-XXXX} biçiminde gösterilir.
 * <p>
 * Alfabede karışan I, L, O, U yok. Kullanıcı yine de yazarsa Crockford kuralıyla düzeltilir
 * (O → 0, I/L → 1); tireler, boşluklar ve büyük/küçük harf önemsizdir.
 */
public final class ParticipantCodes {

    public static final String ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";
    public static final int LENGTH = 12;
    private static final int GROUP = 4;

    private static final SecureRandom RANDOM = new SecureRandom();

    private ParticipantCodes() {
    }

    // Yeni rastgele kod, gösterim biçiminde (tireli)
    public static String generate() {
        StringBuilder sb = new StringBuilder(LENGTH + LENGTH / GROUP);
        for (int i = 0; i < LENGTH; i++) {
            if (i > 0 && i % GROUP == 0) {
                sb.append('-');
            }
            sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }

    // Hash'lenen kanonik biçim: tiresiz, büyük harf, Crockford düzeltmeli. Geçersizse null.
    public static String normalize(String raw) {
        if (raw == null || raw.length() > 64) {
            return null;
        }
        StringBuilder sb = new StringBuilder(LENGTH);
        for (char c : raw.toUpperCase(Locale.ROOT).toCharArray()) {
            if (c == '-' || Character.isWhitespace(c)) {
                continue;
            }
            char mapped = switch (c) {
                case 'O' -> '0';
                case 'I', 'L' -> '1';
                default -> c;
            };
            if (ALPHABET.indexOf(mapped) < 0) {
                return null;
            }
            sb.append(mapped);
        }
        return sb.length() == LENGTH ? sb.toString() : null;
    }
}

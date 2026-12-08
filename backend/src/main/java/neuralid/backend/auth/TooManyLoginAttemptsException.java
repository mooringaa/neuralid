package neuralid.backend.auth;

// 429: aynı IP'den kısa sürede çok fazla giriş denemesi
public class TooManyLoginAttemptsException extends RuntimeException {
    public TooManyLoginAttemptsException() {
        super("Too many login attempts, try again in a minute");
    }
}

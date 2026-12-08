package neuralid.backend.auth;

// 401. Kod yanlış, formatı bozuk ya da iptal edilmiş: hangisi olduğu dışarı söylenmez.
public class InvalidCodeException extends RuntimeException {
    public InvalidCodeException() {
        super("Invalid participant code");
    }
}

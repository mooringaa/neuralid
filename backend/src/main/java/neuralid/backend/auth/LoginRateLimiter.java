package neuralid.backend.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * IP başına sabit pencereli giriş sınırı (varsayılan dakikada 10). Yalnızca bellekte: IP'ler
 * kaydedilmez (onay metni), uygulama yeniden başlayınca sayaçlar sıfırlanır. Tek backend için
 * yeterli; birden fazla sunucuda paylaşılan bir sayaç gerekir.
 */
@Component
public class LoginRateLimiter {

    static final long WINDOW_MS = 60_000;
    private static final int CLEANUP_THRESHOLD = 10_000;

    private record Window(long startMs, int count) {
    }

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final int maxAttempts;
    private final Clock clock;

    public LoginRateLimiter(@Value("${neuralid.auth.login-attempts-per-minute:10}") int maxAttempts, Clock clock) {
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("neuralid.auth.login-attempts-per-minute must be at least 1");
        }
        this.maxAttempts = maxAttempts;
        this.clock = clock;
    }

    // Denemeyi sayar; sınır aşıldıysa false
    public boolean tryAcquire(String key) {
        long now = clock.millis();
        if (windows.size() > CLEANUP_THRESHOLD) {
            windows.values().removeIf(w -> now - w.startMs() >= WINDOW_MS);
        }
        Window w = windows.compute(key, (k, old) ->
                old == null || now - old.startMs() >= WINDOW_MS ? new Window(now, 1) : new Window(old.startMs(), old.count() + 1));
        return w.count() <= maxAttempts;
    }
}

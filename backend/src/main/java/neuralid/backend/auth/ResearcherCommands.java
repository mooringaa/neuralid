package neuralid.backend.auth;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ExitCodeGenerator;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Araştırmacı komutları. Web sunucusu açılmadan çalışır (BackendApplication) ve biter:
 * <pre>
 * ./mvnw spring-boot:run -Dspring-boot.run.arguments="--issue-codes=20"
 * ./mvnw spring-boot:run -Dspring-boot.run.arguments="--issue-codes=20 --codes-out=/guvenli/yer/kodlar.csv"
 * ./mvnw spring-boot:run -Dspring-boot.run.arguments="--revoke-code=K7QF-M2XP-9DTA"
 * ./mvnw spring-boot:run -Dspring-boot.run.arguments="--reissue-code=&lt;participant-id&gt;"
 * </pre>
 * Kodlar terminale yazılmaz (geçmişte ve loglarda kalmasın); yalnızca CSV'ye. CSV, kodlarla
 * katılımcı ID'leri arasındaki tek anahtardır: güvenli bir yerde saklayın, repoya koymayın.
 */
@Component
public class ResearcherCommands implements ApplicationRunner, ExitCodeGenerator {

    public static final String ISSUE = "issue-codes";
    public static final String OUT = "codes-out";
    public static final String REVOKE = "revoke-code";
    public static final String REISSUE = "reissue-code";
    private static final Set<String> COMMANDS = Set.of(ISSUE, REVOKE, REISSUE);
    static final int MAX_ISSUE = 1000;

    private final ParticipantCodeService codeService;
    private final Clock clock;
    private PrintStream out = System.out;
    private PrintStream err = System.err;
    private int exitCode = 0;

    public ResearcherCommands(ParticipantCodeService codeService, Clock clock) {
        this.codeService = codeService;
        this.clock = clock;
    }

    // Uygulama web sunucusuz başlatılsın mı? (main, Spring ayağa kalkmadan önce sorar)
    public static boolean isCommand(String[] args) {
        for (String a : args) {
            for (String c : COMMANDS) {
                if (a.startsWith("--" + c + "=") || a.equals("--" + c)) {
                    return true;
                }
            }
        }
        return false;
    }

    void setStreams(PrintStream out, PrintStream err) {
        this.out = out;
        this.err = err;
    }

    @Override
    public int getExitCode() {
        return exitCode;
    }

    @Override
    public void run(ApplicationArguments args) {
        List<String> given = COMMANDS.stream().filter(args::containsOption).toList();
        if (given.isEmpty()) {
            return; // normal sunucu çalışması
        }
        if (given.size() > 1) {
            fail("Tek seferde bir komut verin: " + given);
            return;
        }
        try {
            switch (given.getFirst()) {
                case ISSUE -> issue(single(args, ISSUE), args.containsOption(OUT) ? single(args, OUT) : null);
                case REVOKE -> revoke(single(args, REVOKE));
                case REISSUE -> reissue(single(args, REISSUE), args.containsOption(OUT) ? single(args, OUT) : null);
                default -> throw new IllegalStateException();
            }
        } catch (IllegalArgumentException | IOException e) {
            fail(e.getMessage());
        }
    }

    private void issue(String countArg, String outArg) throws IOException {
        int count;
        try {
            count = Integer.parseInt(countArg);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("--" + ISSUE + " bir sayı olmalı: " + countArg);
        }
        if (count < 1 || count > MAX_ISSUE) {
            throw new IllegalArgumentException("--" + ISSUE + " 1 ile " + MAX_ISSUE + " arasında olmalı");
        }
        Path file = outputPath(outArg);
        ensureWritable(file);
        List<ParticipantCodeService.IssuedCode> codes = codeService.issueForNewParticipants(count);
        writeCsv(file, codes);
        out.println(count + " katılımcı ve kod oluşturuldu: " + file.toAbsolutePath());
    }

    private void revoke(String code) {
        Optional<UUID> participant = codeService.revoke(code);
        if (participant.isEmpty()) {
            fail("Geçerli bir kod bulunamadı (yanlış ya da zaten iptal edilmiş).");
            return;
        }
        out.println("Kod iptal edildi, açık girişler kapatıldı. Katılımcı: " + participant.get());
    }

    private void reissue(String participantArg, String outArg) throws IOException {
        UUID participantId;
        try {
            participantId = UUID.fromString(participantArg);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("--" + REISSUE + " bir katılımcı ID'si (UUID) olmalı: " + participantArg);
        }
        Path file = outputPath(outArg);
        ensureWritable(file);
        ParticipantCodeService.IssuedCode code = codeService.reissue(participantId);
        writeCsv(file, List.of(code));
        out.println("Eski kod iptal edildi, yeni kod yazıldı: " + file.toAbsolutePath());
    }

    private Path outputPath(String outArg) {
        if (outArg != null && !outArg.isBlank()) {
            return Path.of(outArg);
        }
        String stamp = LocalDateTime.now(clock).format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        return Path.of("participant-codes-" + stamp + ".csv");
    }

    // Kodlar üretilmeden önce: dosya yazılamazsa DB'de sahipsiz kod kalmasın
    private static void ensureWritable(Path file) throws IOException {
        if (Files.exists(file)) {
            throw new FileAlreadyExistsException(file + " zaten var; üzerine yazılmaz");
        }
        Path dir = file.toAbsolutePath().getParent();
        if (dir == null || !Files.isDirectory(dir) || !Files.isWritable(dir)) {
            throw new IOException("Klasör yazılabilir değil: " + dir);
        }
    }

    private static void writeCsv(Path file, List<ParticipantCodeService.IssuedCode> codes) throws IOException {
        StringBuilder sb = new StringBuilder("participant_id,code\n");
        for (ParticipantCodeService.IssuedCode c : codes) {
            sb.append(c.participantId()).append(',').append(c.code()).append('\n');
        }
        Files.writeString(file, sb, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
        try {
            Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-------"));
        } catch (UnsupportedOperationException | IOException ignored) {
            // Windows: POSIX izinleri yok; dosyayı elle koruyun
        }
    }

    private static String single(ApplicationArguments args, String name) {
        List<String> values = args.getOptionValues(name);
        if (values == null || values.size() != 1 || values.getFirst().isBlank()) {
            throw new IllegalArgumentException("--" + name + "=<değer> biçiminde tek bir değer verin");
        }
        return values.getFirst();
    }

    private void fail(String message) {
        err.println("Hata: " + message);
        exitCode = 1;
    }
}

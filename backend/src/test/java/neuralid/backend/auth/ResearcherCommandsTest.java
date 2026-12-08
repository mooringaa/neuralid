package neuralid.backend.auth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.DefaultApplicationArguments;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ResearcherCommandsTest {

    @TempDir
    Path dir;

    private final ParticipantCodeService service = mock(ParticipantCodeService.class);
    private final ResearcherCommands commands =
            new ResearcherCommands(service, new MutableClock(Instant.parse("2026-12-08T10:00:00Z")));
    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();

    @BeforeEach
    void streams() {
        commands.setStreams(new PrintStream(out, true, StandardCharsets.UTF_8), new PrintStream(err, true, StandardCharsets.UTF_8));
    }

    private void run(String... args) {
        commands.run(new DefaultApplicationArguments(args));
    }

    @Test
    void detectsCommands() {
        assertTrue(ResearcherCommands.isCommand(new String[]{"--issue-codes=5"}));
        assertTrue(ResearcherCommands.isCommand(new String[]{"--revoke-code=X"}));
        assertFalse(ResearcherCommands.isCommand(new String[]{}));
        assertFalse(ResearcherCommands.isCommand(new String[]{"--server.port=9090"}));
    }

    @Test
    void noCommandDoesNothing() {
        run("--server.port=9090");
        verifyNoInteractions(service);
        assertEquals(0, commands.getExitCode());
    }

    @Test
    void issueWritesCsvButNeverPrintsCodes() throws Exception {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        when(service.issueForNewParticipants(2)).thenReturn(List.of(
                new ParticipantCodeService.IssuedCode(a, "AAAA-BBBB-CCCC"),
                new ParticipantCodeService.IssuedCode(b, "DDDD-EEEE-FFFF")));
        Path file = dir.resolve("codes.csv");

        run("--issue-codes=2", "--codes-out=" + file);

        assertEquals(0, commands.getExitCode(), err.toString());
        assertEquals(List.of("participant_id,code", a + ",AAAA-BBBB-CCCC", b + ",DDDD-EEEE-FFFF"),
                Files.readAllLines(file));
        assertFalse(out.toString().contains("AAAA-BBBB-CCCC"), "kod terminale yazılmamalı");
    }

    @Test
    void refusesToOverwriteAndIssuesNothing() throws Exception {
        Path file = Files.writeString(dir.resolve("codes.csv"), "eski");
        run("--issue-codes=2", "--codes-out=" + file);
        assertEquals(1, commands.getExitCode());
        verify(service, never()).issueForNewParticipants(anyInt());
        assertEquals("eski", Files.readString(file));
    }

    @Test
    void rejectsBadCounts() {
        for (String bad : new String[]{"0", "-1", "abc", String.valueOf(ResearcherCommands.MAX_ISSUE + 1)}) {
            ResearcherCommands c = new ResearcherCommands(service, new MutableClock(Instant.EPOCH));
            c.setStreams(new PrintStream(out), new PrintStream(err));
            c.run(new DefaultApplicationArguments("--issue-codes=" + bad, "--codes-out=" + dir.resolve(bad + ".csv")));
            assertEquals(1, c.getExitCode(), bad);
        }
        verifyNoInteractions(service);
    }

    @Test
    void revokeReportsParticipantOrFails() {
        UUID pid = UUID.randomUUID();
        when(service.revoke("K7QF-M2XP-9DTA")).thenReturn(Optional.of(pid));
        run("--revoke-code=K7QF-M2XP-9DTA");
        assertEquals(0, commands.getExitCode());
        assertTrue(out.toString().contains(pid.toString()));

        when(service.revoke("YANLIS")).thenReturn(Optional.empty());
        run("--revoke-code=YANLIS");
        assertEquals(1, commands.getExitCode());
    }

    @Test
    void reissueWritesNewCode() throws Exception {
        UUID pid = UUID.randomUUID();
        when(service.reissue(pid)).thenReturn(new ParticipantCodeService.IssuedCode(pid, "GGGG-HHHH-JJJJ"));
        Path file = dir.resolve("new.csv");

        run("--reissue-code=" + pid, "--codes-out=" + file);

        assertEquals(0, commands.getExitCode(), err.toString());
        assertEquals(List.of("participant_id,code", pid + ",GGGG-HHHH-JJJJ"), Files.readAllLines(file));
    }

    @Test
    void reissueRejectsNonUuid() {
        run("--reissue-code=P07");
        assertEquals(1, commands.getExitCode());
        verifyNoInteractions(service);
    }

    @Test
    void onlyOneCommandAtATime() {
        run("--issue-codes=1", "--revoke-code=X");
        assertEquals(1, commands.getExitCode());
        verifyNoInteractions(service);
    }
}

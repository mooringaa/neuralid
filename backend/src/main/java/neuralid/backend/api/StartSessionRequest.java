package neuralid.backend.api;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

// Katılımcı gövdeden değil giriş cookie'sinden gelir; onay girişte alınır.
// Eski frontend'in gönderdiği userID / consentGiven alanları yok sayılır.
public record StartSessionRequest(
        @NotNull UUID taskID
) {
}
package br.com.bicoja.disputes.dto;

import br.com.bicoja.disputes.DisputeReason;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DisputeRequest(
        @NotNull(message = "Escolha o motivo")
        DisputeReason reason,

        @NotBlank(message = "Escreva o que aconteceu para a equipe analisar.")
        @Size(max = 2000, message = "O texto pode ter até 2000 caracteres")
        String description) {
}

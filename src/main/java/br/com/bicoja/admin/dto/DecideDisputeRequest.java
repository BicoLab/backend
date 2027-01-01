package br.com.bicoja.admin.dto;

import br.com.bicoja.disputes.DisputeDecision;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DecideDisputeRequest(
        @NotNull(message = "Escolha a decisão")
        DisputeDecision decision,

        /** Optional and only for the team. */
        @Size(max = 1000, message = "A observação pode ter até 1000 caracteres")
        String note) {
}

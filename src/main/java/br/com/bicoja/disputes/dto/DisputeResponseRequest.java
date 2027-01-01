package br.com.bicoja.disputes.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** What the professional answers to a dispute. */
public record DisputeResponseRequest(
        @NotBlank(message = "Escreva a sua resposta")
        @Size(max = 2000, message = "O texto pode ter até 2000 caracteres")
        String text) {
}

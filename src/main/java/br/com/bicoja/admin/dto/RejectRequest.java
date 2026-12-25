package br.com.bicoja.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RejectRequest(
        @NotBlank(message = "Escreva o motivo. A pessoa recebe esse texto.")
        @Size(max = 500, message = "O motivo pode ter até 500 caracteres")
        String reason) {
}

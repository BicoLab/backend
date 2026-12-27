package br.com.bicoja.applications.dto;

import jakarta.validation.constraints.Size;

/** The first message to the client is optional. */
public record ApplyRequest(
        @Size(max = 1000, message = "A mensagem pode ter até 1000 caracteres")
        String message) {
}

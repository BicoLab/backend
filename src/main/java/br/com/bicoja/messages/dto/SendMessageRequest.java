package br.com.bicoja.messages.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SendMessageRequest(
        @NotBlank(message = "Escreva a mensagem")
        @Size(max = 1000, message = "A mensagem pode ter até 1000 caracteres")
        String text) {
}

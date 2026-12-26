package br.com.bicoja.jobs.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record CreateJobRequest(
        @NotBlank(message = "Escolha o tipo de serviço")
        String categorySlug,

        @NotBlank(message = "Escreva um título")
        @Size(max = 80, message = "O título pode ter até 80 caracteres")
        String title,

        @NotBlank(message = "Descreva o serviço")
        @Size(max = 2000, message = "A descrição pode ter até 2000 caracteres")
        String description,

        @Size(max = 20, message = "Liste até 20 tarefas")
        List<@NotBlank(message = "Escreva a tarefa")
             @Size(max = 120, message = "Cada tarefa pode ter até 120 caracteres") String> tasks,

        @NotNull(message = "Informe o início")
        Instant startsAt,

        @NotNull(message = "Informe o prazo")
        Instant deadlineAt,

        @NotBlank(message = "Informe o endereço")
        @Size(max = 200, message = "O endereço pode ter até 200 caracteres")
        String addressText,

        @NotBlank(message = "Informe o bairro")
        @Size(max = 80, message = "O bairro pode ter até 80 caracteres")
        String neighborhood,

        @NotNull(message = "Marque o local no mapa")
        @DecimalMin(value = "-90", message = "Local inválido")
        @DecimalMax(value = "90", message = "Local inválido")
        Double lat,

        @NotNull(message = "Marque o local no mapa")
        @DecimalMin(value = "-180", message = "Local inválido")
        @DecimalMax(value = "180", message = "Local inválido")
        Double lng,

        @NotNull(message = "Informe o valor")
        @DecimalMin(value = "0.01", message = "O valor precisa ser maior que zero")
        @Digits(integer = 10, fraction = 2, message = "Valor inválido")
        BigDecimal price) {

    /** The task list is optional. */
    public CreateJobRequest {
        tasks = tasks == null ? List.of() : tasks;
    }
}

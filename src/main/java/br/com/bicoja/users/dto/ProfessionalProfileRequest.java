package br.com.bicoja.users.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.DayOfWeek;
import java.util.Set;

public record ProfessionalProfileRequest(
        @NotEmpty(message = "Marque pelo menos um serviço")
        Set<@NotNull(message = "Serviço inválido") String> skills,

        @NotNull(message = "Informe até que distância você trabalha")
        @Min(value = 1, message = "A distância precisa ser de 1 a 50 km")
        @Max(value = 50, message = "A distância precisa ser de 1 a 50 km")
        Integer radiusKm,

        @NotNull(message = "Informe o local de trabalho")
        @DecimalMin(value = "-90", message = "Local de trabalho inválido")
        @DecimalMax(value = "90", message = "Local de trabalho inválido")
        Double lat,

        @NotNull(message = "Informe o local de trabalho")
        @DecimalMin(value = "-180", message = "Local de trabalho inválido")
        @DecimalMax(value = "180", message = "Local de trabalho inválido")
        Double lng,

        @NotEmpty(message = "Marque pelo menos um dia")
        Set<@NotNull(message = "Dia inválido") DayOfWeek> availableDays,

        @Size(max = 500, message = "A apresentação pode ter até 500 caracteres")
        String bio) {
}

package br.com.bicoja.payments.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record WithdrawRequest(
        @NotNull(message = "Informe o valor")
        @Digits(integer = 10, fraction = 2, message = "Valor inválido")
        BigDecimal amount) {
}

package br.com.bicoja.applications.dto;

import br.com.bicoja.payments.Payment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** The Pix the client has to pay to complete the hiring. */
public record HireResponse(
        UUID paymentId,

        String pixCode,

        Instant expiresAt,

        BigDecimal amount) {

    public static HireResponse from(Payment payment) {
        return new HireResponse(payment.getId(), payment.getPixCode(), payment.getExpiresAt(), payment.getAmount());
    }
}

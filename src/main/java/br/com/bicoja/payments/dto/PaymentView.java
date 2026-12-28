package br.com.bicoja.payments.dto;

import br.com.bicoja.payments.Payment;
import br.com.bicoja.payments.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** The payment as the client sees it in the job. */
public record PaymentView(
        UUID id,

        PaymentStatus status,

        BigDecimal amount,

        BigDecimal commission,

        BigDecimal net,

        String pixCode,

        Instant expiresAt) {

    public static PaymentView from(Payment payment) {
        return new PaymentView(payment.getId(), payment.getStatus(), payment.getAmount(), payment.getCommission(),
                payment.getNet(), payment.getPixCode(), payment.getExpiresAt());
    }
}

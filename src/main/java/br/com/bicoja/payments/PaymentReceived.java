package br.com.bicoja.payments;

import java.util.UUID;

/** Published when the client's Pix is paid; listeners run in the same transaction as the payment. */
public record PaymentReceived(
        UUID jobId,

        UUID applicationId) {
}

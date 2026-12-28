package br.com.bicoja.payments;

import java.time.Instant;

/** A Pix charge created by the gateway, waiting to be paid. */
public record PixCharge(
        String reference,

        String copyPasteCode,

        Instant expiresAt) {
}

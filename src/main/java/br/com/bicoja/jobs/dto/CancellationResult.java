package br.com.bicoja.jobs.dto;

import java.math.BigDecimal;

/** How much of the payment goes back to the client. */
public record CancellationResult(
        int refundPercent,

        BigDecimal refunded,

        BigDecimal retained) {

    private static final BigDecimal ZERO = new BigDecimal("0.00");

    /** The job was still open, so there was no payment to give back. */
    public static CancellationResult nothingPaid() {
        return new CancellationResult(0, ZERO, ZERO);
    }
}

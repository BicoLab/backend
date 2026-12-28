package br.com.bicoja.payments;

public enum PaymentStatus {

    AWAITING_PAYMENT,
    /** Paid by the client and kept until the job is done. */
    HELD,
    RELEASED,
    REFUNDED,
    PARTIALLY_REFUNDED,
    /** The Pix was not paid in time. */
    EXPIRED
}

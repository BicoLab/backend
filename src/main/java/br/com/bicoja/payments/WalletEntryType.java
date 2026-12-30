package br.com.bicoja.payments;

public enum WalletEntryType {

    /** The professional's part of a completed job. */
    JOB_PAYMENT,
    /** What the client did not get back from a late cancellation. */
    CANCELLATION_RETAINED,
    PIX_WITHDRAWAL
}

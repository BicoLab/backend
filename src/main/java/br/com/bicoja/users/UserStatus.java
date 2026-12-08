package br.com.bicoja.users;

public enum UserStatus {
    /** Signed up, still has to send the ID document and the selfie. */
    PENDING_DOCUMENTS,
    /** Documents sent, waiting for an admin. */
    PENDING_REVIEW,
    APPROVED,
    REJECTED
}

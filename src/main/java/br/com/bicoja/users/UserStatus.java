package br.com.bicoja.users;

public enum UserStatus {
    /** Signed up, still has to send the ID document and the selfie. */
    PENDING_DOCUMENTS,
    /** Documents sent, waiting for an admin. */
    PENDING_REVIEW,
    APPROVED,
    /** The team sent the sign-up back with a reason; the user cannot use the app until they resend the documents. */
    REJECTED,
    /** Account closed after a severe report; the CPF stays registered. */
    CLOSED
}

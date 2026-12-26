package br.com.bicoja.jobs;

public enum JobStatus {

    OPEN,
    HIRED,
    IN_PROGRESS,
    AWAITING_CONFIRMATION,
    DISPUTED,
    COMPLETED,
    CANCELED;

    /** Paid and not canceled: the two sides see each other's phone, and the professional sees the address. */
    public boolean contactUnlocked() {
        return this != OPEN && this != CANCELED;
    }
}

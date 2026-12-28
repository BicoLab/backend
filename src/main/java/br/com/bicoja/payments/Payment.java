package br.com.bicoja.payments;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** What the client pays to hire one applicant, and how it is split between the professional and the app. */
@Entity
@Table(name = "payments")
public class Payment {

    @Id
    private UUID id;

    private UUID jobId;
    private UUID applicationId;
    private BigDecimal amount;
    private BigDecimal commission;
    private BigDecimal net;

    @Enumerated(EnumType.STRING)
    private PaymentStatus status;

    private String reference;
    private String pixCode;
    private Instant expiresAt;
    private BigDecimal refundedAmount;
    private Instant createdAt;

    protected Payment() {
    }

    /** A new charge, waiting for the client to pay the Pix. */
    Payment(UUID id, UUID jobId, UUID applicationId, BigDecimal amount, BigDecimal commission, PixCharge charge,
            Instant createdAt) {
        this.id = id;
        this.jobId = jobId;
        this.applicationId = applicationId;
        this.amount = amount;
        this.commission = commission;
        this.net = amount.subtract(commission);
        this.status = PaymentStatus.AWAITING_PAYMENT;
        this.reference = charge.reference();
        this.pixCode = charge.copyPasteCode();
        this.expiresAt = charge.expiresAt();
        this.refundedAmount = new BigDecimal("0.00");
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getJobId() { return jobId; }
    public UUID getApplicationId() { return applicationId; }
    public BigDecimal getAmount() { return amount; }
    public BigDecimal getCommission() { return commission; }
    public BigDecimal getNet() { return net; }
    public PaymentStatus getStatus() { return status; }
    public String getReference() { return reference; }
    public String getPixCode() { return pixCode; }
    public Instant getExpiresAt() { return expiresAt; }
    public BigDecimal getRefundedAmount() { return refundedAmount; }
    public Instant getCreatedAt() { return createdAt; }

    /** Whether the Pix can no longer be paid, even if the scheduler has not marked it yet. */
    boolean expiredAt(Instant now) {
        return status == PaymentStatus.EXPIRED
                || status == PaymentStatus.AWAITING_PAYMENT && !now.isBefore(expiresAt);
    }

    void expire() {
        status = PaymentStatus.EXPIRED;
    }

    void hold() {
        status = PaymentStatus.HELD;
    }

    void release() {
        status = PaymentStatus.RELEASED;
    }

    void refund(BigDecimal value) {
        refundedAmount = value;
        status = value.compareTo(amount) == 0 ? PaymentStatus.REFUNDED : PaymentStatus.PARTIALLY_REFUNDED;
    }
}

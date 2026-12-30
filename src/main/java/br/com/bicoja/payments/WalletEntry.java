package br.com.bicoja.payments;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Money that entered (positive) or left (negative) someone's wallet. */
@Entity
@Table(name = "wallet_entries")
public class WalletEntry {

    @Id
    private UUID id;

    private UUID userId;
    private UUID jobId;

    @Enumerated(EnumType.STRING)
    private WalletEntryType type;

    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    private WithdrawalStatus status;

    private Instant createdAt;

    protected WalletEntry() {
    }

    private WalletEntry(UUID userId, UUID jobId, WalletEntryType type, BigDecimal amount, WithdrawalStatus status,
                        Instant createdAt) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.jobId = jobId;
        this.type = type;
        this.amount = amount;
        this.status = status;
        this.createdAt = createdAt;
    }

    static WalletEntry credit(UUID userId, UUID jobId, WalletEntryType type, BigDecimal amount, Instant createdAt) {
        return new WalletEntry(userId, jobId, type, amount, null, createdAt);
    }

    /** The simulated Pix arrives at once, so the withdrawal is born paid. */
    static WalletEntry withdrawal(UUID userId, BigDecimal amount, Instant createdAt) {
        return new WalletEntry(userId, null, WalletEntryType.PIX_WITHDRAWAL, amount.negate(), WithdrawalStatus.PAID,
                createdAt);
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public UUID getJobId() { return jobId; }
    public WalletEntryType getType() { return type; }
    public BigDecimal getAmount() { return amount; }
    public WithdrawalStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}

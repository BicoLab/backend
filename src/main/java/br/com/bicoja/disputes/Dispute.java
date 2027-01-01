package br.com.bicoja.disputes;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** The client says a finished job was not done as agreed, and the team decides who gets the money. */
@Entity
@Table(name = "disputes")
public class Dispute {

    @Id
    private UUID id;

    private String code;
    private UUID jobId;
    private UUID openedBy;

    @Enumerated(EnumType.STRING)
    private DisputeReason reason;

    private String description;
    private String professionalResponse;

    @Enumerated(EnumType.STRING)
    private DisputeStatus status;

    @Enumerated(EnumType.STRING)
    private DisputeDecision decision;

    private String decisionNote;
    private UUID resolvedBy;
    private Instant createdAt;
    private Instant resolvedAt;

    protected Dispute() {
    }

    /** A new dispute, waiting for the team. */
    Dispute(String code, UUID jobId, UUID openedBy, DisputeReason reason, String description, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.code = code;
        this.jobId = jobId;
        this.openedBy = openedBy;
        this.reason = reason;
        this.description = description.trim();
        this.status = DisputeStatus.OPEN;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public String getCode() { return code; }
    public UUID getJobId() { return jobId; }
    public UUID getOpenedBy() { return openedBy; }
    public DisputeReason getReason() { return reason; }
    public String getDescription() { return description; }
    public String getProfessionalResponse() { return professionalResponse; }
    public DisputeStatus getStatus() { return status; }
    public DisputeDecision getDecision() { return decision; }
    public String getDecisionNote() { return decisionNote; }
    public UUID getResolvedBy() { return resolvedBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getResolvedAt() { return resolvedAt; }

    void respond(String response) {
        professionalResponse = response.trim();
    }

    void resolve(DisputeDecision decision, String note, UUID adminId, Instant at) {
        this.decision = decision;
        this.decisionNote = note;
        this.resolvedBy = adminId;
        this.resolvedAt = at;
        this.status = DisputeStatus.RESOLVED;
    }
}

package br.com.bicoja.applications;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** A professional offering to do a job; there is at most one per job and professional. */
@Entity
@Table(name = "job_applications")
public class JobApplication {

    @Id
    private UUID id;

    private UUID jobId;
    private UUID professionalId;
    private UUID conversationId;

    @Enumerated(EnumType.STRING)
    private ApplicationStatus status;

    private Instant createdAt;

    protected JobApplication() {
    }

    JobApplication(UUID jobId, UUID professionalId, UUID conversationId, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.jobId = jobId;
        this.professionalId = professionalId;
        this.conversationId = conversationId;
        this.status = ApplicationStatus.APPLIED;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getJobId() { return jobId; }
    public UUID getProfessionalId() { return professionalId; }
    public UUID getConversationId() { return conversationId; }
    public ApplicationStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }

    void accept() {
        status = ApplicationStatus.ACCEPTED;
    }

    void reject() {
        status = ApplicationStatus.REJECTED;
    }
}

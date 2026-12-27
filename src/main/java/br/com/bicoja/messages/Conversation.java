package br.com.bicoja.messages;

import br.com.bicoja.jobs.Job;
import br.com.bicoja.jobs.JobRole;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** What the client of a job and one of its applicants write to each other. */
@Entity
@Table(name = "conversations")
public class Conversation {

    @Id
    private UUID id;

    private UUID jobId;
    private UUID clientId;
    private UUID professionalId;
    private Instant createdAt;

    protected Conversation() {
    }

    Conversation(Job job, UUID professionalId, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.jobId = job.getId();
        this.clientId = job.getClientId();
        this.professionalId = professionalId;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getJobId() { return jobId; }
    public UUID getClientId() { return clientId; }
    public UUID getProfessionalId() { return professionalId; }
    public Instant getCreatedAt() { return createdAt; }

    /** VIEWER means the person is not part of the conversation. */
    public JobRole roleOf(UUID userId) {
        if (userId.equals(clientId)) {
            return JobRole.CLIENT;
        }

        return userId.equals(professionalId) ? JobRole.PROFESSIONAL : JobRole.VIEWER;
    }

    public UUID otherSide(UUID userId) {
        return userId.equals(clientId) ? professionalId : clientId;
    }
}

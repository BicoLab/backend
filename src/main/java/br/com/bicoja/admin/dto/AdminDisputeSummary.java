package br.com.bicoja.admin.dto;

import br.com.bicoja.disputes.Dispute;
import br.com.bicoja.disputes.DisputeDecision;
import br.com.bicoja.disputes.DisputeReason;
import br.com.bicoja.disputes.DisputeStatus;
import br.com.bicoja.jobs.Job;

import java.time.Instant;
import java.util.UUID;

public record AdminDisputeSummary(
        UUID id,

        String code,

        UUID jobId,

        String jobCode,

        String jobTitle,

        DisputeReason reason,

        String description,

        String professionalResponse,

        DisputeStatus status,

        DisputeDecision decision,

        Instant createdAt) {

    public static AdminDisputeSummary of(Dispute dispute, Job job) {
        return new AdminDisputeSummary(dispute.getId(), dispute.getCode(), job.getId(), job.getCode(),
                job.getTitle(), dispute.getReason(), dispute.getDescription(), dispute.getProfessionalResponse(),
                dispute.getStatus(), dispute.getDecision(), dispute.getCreatedAt());
    }
}

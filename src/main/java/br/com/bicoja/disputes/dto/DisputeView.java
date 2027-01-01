package br.com.bicoja.disputes.dto;

import br.com.bicoja.disputes.Dispute;
import br.com.bicoja.disputes.DisputeDecision;
import br.com.bicoja.disputes.DisputeReason;
import br.com.bicoja.disputes.DisputeStatus;

import java.util.UUID;

/** The dispute as the two sides see it in the job. */
public record DisputeView(
        UUID id,

        DisputeReason reason,

        String description,

        /** Null until the professional answers. */
        String professionalResponse,

        DisputeStatus status,

        /** Null while it is open. */
        DisputeDecision decision) {

    public static DisputeView from(Dispute dispute) {
        return new DisputeView(dispute.getId(), dispute.getReason(), dispute.getDescription(),
                dispute.getProfessionalResponse(), dispute.getStatus(), dispute.getDecision());
    }
}

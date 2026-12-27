package br.com.bicoja.applications.dto;

import br.com.bicoja.applications.ApplicationStatus;
import br.com.bicoja.users.dto.RatingSummary;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** What the client sees of someone who applied. Never add the phone here. */
public record ApplicantView(
        UUID id,

        ApplicationStatus status,

        Professional professional,

        RatingSummary asProfessional,

        BigDecimal distanceKm,

        List<String> skills,

        /** Null when the professional wrote nothing yet. */
        String firstMessage,

        UUID conversationId) {

    public record Professional(
            UUID id,

            String name,

            String neighborhood) {
    }
}

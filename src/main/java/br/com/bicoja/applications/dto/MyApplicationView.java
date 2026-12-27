package br.com.bicoja.applications.dto;

import br.com.bicoja.applications.ApplicationStatus;
import br.com.bicoja.jobs.dto.JobSummary;

import java.util.UUID;

public record MyApplicationView(
        UUID id,

        ApplicationStatus status,

        JobSummary job,

        UUID conversationId) {
}

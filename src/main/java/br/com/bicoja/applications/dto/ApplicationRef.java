package br.com.bicoja.applications.dto;

import br.com.bicoja.applications.ApplicationStatus;
import br.com.bicoja.applications.JobApplication;

import java.util.UUID;

/** The professional's own application to a job. */
public record ApplicationRef(
        UUID id,

        ApplicationStatus status,

        UUID conversationId) {

    public static ApplicationRef from(JobApplication application) {
        return new ApplicationRef(application.getId(), application.getStatus(), application.getConversationId());
    }
}

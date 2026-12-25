package br.com.bicoja.admin.dto;

import br.com.bicoja.users.DocumentType;
import br.com.bicoja.users.UserStatus;
import br.com.bicoja.users.dto.RatingSummary;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AdminUserSummary(
        UUID id,

        String name,

        String cpf,

        UserStatus status,

        int age,

        boolean canWork,

        String neighborhood,

        Instant createdAt,

        Instant documentsSentAt,

        DocumentType documentType,

        List<String> skills,

        RatingSummary asProfessional,

        RatingSummary asClient,

        int completedJobs,

        boolean suspended,

        /** Always null until suspensions exist (task 14). */
        Object suspension) {
}

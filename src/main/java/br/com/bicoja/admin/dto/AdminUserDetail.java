package br.com.bicoja.admin.dto;

import br.com.bicoja.users.UserStatus;
import br.com.bicoja.users.dto.AddressDto;
import br.com.bicoja.users.dto.RatingSummary;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record AdminUserDetail(
        UUID id,

        String name,

        String cpf,

        LocalDate birthDate,

        int age,

        String phone,

        String email,

        AddressDto address,

        UserStatus status,

        String rejectionReason,

        boolean canWork,

        List<String> skills,

        Instant createdAt,

        List<AdminDocument> documents,

        RatingSummary asProfessional,

        RatingSummary asClient,

        /** Always null until suspensions exist (task 14). */
        Object suspension) {
}

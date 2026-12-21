package br.com.bicoja.users.dto;

import br.com.bicoja.users.DocumentType;
import br.com.bicoja.users.UserStatus;

import java.util.List;

public record AccountStatusResponse(
        UserStatus status,

        String rejectionReason,

        boolean canUseApp,

        List<DocumentType> documents) {
}

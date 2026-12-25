package br.com.bicoja.admin.dto;

import br.com.bicoja.users.DocumentType;

import java.time.Instant;

public record AdminDocument(
        DocumentType type,

        String fileKey,

        Instant uploadedAt) {
}

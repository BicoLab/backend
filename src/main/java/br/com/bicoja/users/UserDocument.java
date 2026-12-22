package br.com.bicoja.users;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "user_documents")
public class UserDocument {

    @Id
    private UUID id;

    private UUID userId;

    @Enumerated(EnumType.STRING)
    private DocumentType type;

    private String fileKey;
    private Instant uploadedAt;

    protected UserDocument() {
    }

    public UserDocument(UUID userId, DocumentType type, String fileKey, Instant uploadedAt) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.type = type;
        this.fileKey = fileKey;
        this.uploadedAt = uploadedAt;
    }

    /** A new photo of the same type replaces the old one. */
    void replace(String fileKey, Instant uploadedAt) {
        this.fileKey = fileKey;
        this.uploadedAt = uploadedAt;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public DocumentType getType() { return type; }
    public String getFileKey() { return fileKey; }
    public Instant getUploadedAt() { return uploadedAt; }
}

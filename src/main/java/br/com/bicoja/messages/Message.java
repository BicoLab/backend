package br.com.bicoja.messages;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Entity
@Table(name = "messages")
public class Message {

    @Id
    private UUID id;

    private UUID conversationId;
    private UUID senderId;
    private String text;
    private Instant createdAt;
    private Instant readAt;

    protected Message() {
    }

    /** The time keeps only the microseconds the database stores, so the app can ask for messages after it. */
    Message(UUID conversationId, UUID senderId, String text, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.conversationId = conversationId;
        this.senderId = senderId;
        this.text = text;
        this.createdAt = createdAt.truncatedTo(ChronoUnit.MICROS);
    }

    public UUID getId() { return id; }
    public UUID getConversationId() { return conversationId; }
    public UUID getSenderId() { return senderId; }
    public String getText() { return text; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getReadAt() { return readAt; }

    /** Only the person who received the message reads it; the first time counts. */
    void readBy(UUID userId, Instant at) {
        if (readAt == null && !userId.equals(senderId)) {
            readAt = at;
        }
    }
}

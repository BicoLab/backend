package br.com.bicoja.messages;

import java.util.UUID;

/** How many messages of a conversation a person has not read yet. */
public record UnreadCount(
        UUID conversationId,

        long total) {
}

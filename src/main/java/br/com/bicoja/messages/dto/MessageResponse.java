package br.com.bicoja.messages.dto;

import br.com.bicoja.messages.Message;

import java.time.Instant;
import java.util.UUID;

public record MessageResponse(
        UUID id,

        boolean mine,

        String text,

        Instant sentAt) {

    public static MessageResponse from(Message message, UUID viewerId) {
        return new MessageResponse(message.getId(), message.getSenderId().equals(viewerId), message.getText(),
                message.getCreatedAt());
    }
}

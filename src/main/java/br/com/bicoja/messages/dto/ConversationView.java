package br.com.bicoja.messages.dto;

import br.com.bicoja.jobs.Job;
import br.com.bicoja.jobs.JobRole;
import br.com.bicoja.jobs.JobStatus;
import br.com.bicoja.jobs.dto.PersonRef;
import br.com.bicoja.messages.Message;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** A conversation in the list, from the point of view of the person reading it. */
public record ConversationView(
        UUID id,

        JobRole role,

        JobRef job,

        PersonRef other,

        /** Null while nobody wrote anything. */
        LastMessage lastMessage,

        long unread,

        boolean contactUnlocked,

        /** Null before the payment. */
        String otherPhone) {

    public record JobRef(
            UUID id,

            String title,

            BigDecimal price,

            Instant startsAt,

            JobStatus status) {

        public static JobRef from(Job job) {
            return new JobRef(job.getId(), job.getTitle(), job.getPrice(), job.getStartsAt(), job.getStatus());
        }
    }

    public record LastMessage(
            String text,

            Instant sentAt,

            boolean mine) {

        public static LastMessage from(Message message, UUID viewerId) {
            return new LastMessage(message.getText(), message.getCreatedAt(),
                    message.getSenderId().equals(viewerId));
        }
    }
}

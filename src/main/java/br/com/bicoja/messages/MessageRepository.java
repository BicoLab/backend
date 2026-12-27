package br.com.bicoja.messages;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface MessageRepository extends JpaRepository<Message, UUID> {

    List<Message> findByConversationIdOrderByCreatedAt(UUID conversationId);

    List<Message> findByConversationIdAndCreatedAtAfterOrderByCreatedAt(UUID conversationId, Instant after);

    /** The newest message of each conversation. */
    @Query(value = """
            select distinct on (m.conversation_id) m.*
            from messages m
            where m.conversation_id in (:conversationIds)
            order by m.conversation_id, m.created_at desc
            """, nativeQuery = true)
    List<Message> findLast(@Param("conversationIds") Collection<UUID> conversationIds);

    /** The first message the professional wrote in each conversation. */
    @Query(value = """
            select distinct on (m.conversation_id) m.*
            from messages m
            join conversations c on c.id = m.conversation_id and c.professional_id = m.sender_id
            where m.conversation_id in (:conversationIds)
            order by m.conversation_id, m.created_at
            """, nativeQuery = true)
    List<Message> findFirstFromProfessional(@Param("conversationIds") Collection<UUID> conversationIds);

    @Query("""
            select new br.com.bicoja.messages.UnreadCount(m.conversationId, count(m))
            from Message m
            where m.conversationId in :conversationIds and m.senderId <> :userId and m.readAt is null
            group by m.conversationId
            """)
    List<UnreadCount> countUnread(@Param("userId") UUID userId,
                                  @Param("conversationIds") Collection<UUID> conversationIds);
}

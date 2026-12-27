package br.com.bicoja.messages;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ConversationRepository extends JpaRepository<Conversation, UUID> {

    List<Conversation> findByClientIdOrProfessionalId(UUID clientId, UUID professionalId);
}

package br.com.bicoja.users;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserDocumentRepository extends JpaRepository<UserDocument, UUID> {

    List<UserDocument> findByUserIdOrderByType(UUID userId);

    Optional<UserDocument> findByUserIdAndType(UUID userId, DocumentType type);

    Optional<UserDocument> findByFileKey(String fileKey);

    List<UserDocument> findByUserIdIn(Collection<UUID> userIds);
}

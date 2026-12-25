package br.com.bicoja.users;

import br.com.bicoja.files.FileStorage;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class DocumentService {

    private final UserDocumentRepository documents;
    private final UserService userService;
    private final FileStorage storage;
    private final Clock clock;

    public DocumentService(UserDocumentRepository documents, UserService userService, FileStorage storage, Clock clock) {
        this.documents = documents;
        this.userService = userService;
        this.storage = storage;
        this.clock = clock;
    }

    /**
     * Stores the photo, replacing an older one of the same type. With an ID document (RG or CNH) and a selfie,
     * the account goes to PENDING_REVIEW and can use the app right away (automatic approval).
     */
    @Transactional
    public void upload(UUID userId, DocumentType type, MultipartFile file) {
        User user = userService.get(userId);
        String key = storage.save(file);
        Instant now = Instant.now(clock);
        documents.findByUserIdAndType(userId, type)
                .ifPresentOrElse(document -> document.replace(key, now),
                        () -> documents.save(new UserDocument(userId, type, key, now)));
        if (hasIdentityAndSelfie(userId)) {
            user.documentsSent();
        }
    }

    @Transactional(readOnly = true)
    public List<UserDocument> list(UUID userId) {
        return documents.findByUserIdOrderByType(userId);
    }

    /** The documents of several users in one query, for list screens. */
    @Transactional(readOnly = true)
    public List<UserDocument> listFor(Collection<UUID> userIds) {
        return documents.findByUserIdIn(userIds);
    }

    @Transactional(readOnly = true)
    public Optional<UUID> ownerOf(String fileKey) {
        return documents.findByFileKey(fileKey).map(UserDocument::getUserId);
    }

    private boolean hasIdentityAndSelfie(UUID userId) {
        List<DocumentType> types = list(userId).stream().map(UserDocument::getType).toList();

        return types.contains(DocumentType.SELFIE) && types.stream().anyMatch(DocumentType::isIdentity);
    }
}

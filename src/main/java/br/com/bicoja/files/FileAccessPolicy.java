package br.com.bicoja.files;

import br.com.bicoja.users.DocumentService;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Who may download a stored file. */
@Component
public class FileAccessPolicy {

    private final DocumentService documentService;

    public FileAccessPolicy(DocumentService documentService) {
        this.documentService = documentService;
    }

    /** Admins read everything; a user reads their own documents. */
    public boolean canRead(UUID requesterId, boolean requesterIsAdmin, String fileKey) {
        if (requesterIsAdmin) {
            return true;
        }

        return documentService.ownerOf(fileKey).map(requesterId::equals).orElse(false);
    }
}

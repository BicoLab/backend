package br.com.bicoja.files;

import br.com.bicoja.checkin.CheckinService;
import br.com.bicoja.users.DocumentService;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Who may download a stored file. */
@Component
public class FileAccessPolicy {

    private final DocumentService documentService;
    private final CheckinService checkinService;

    public FileAccessPolicy(DocumentService documentService, CheckinService checkinService) {
        this.documentService = documentService;
        this.checkinService = checkinService;
    }

    /** Admins read everything; a user reads their own documents and the arrival photos of their jobs. */
    public boolean canRead(UUID requesterId, boolean requesterIsAdmin, String fileKey) {
        if (requesterIsAdmin) {
            return true;
        }

        return documentService.ownerOf(fileKey)
                .map(requesterId::equals)
                .orElseGet(() -> checkinService.canSeePhoto(requesterId, fileKey));
    }
}

package br.com.bicoja.users;

import br.com.bicoja.shared.security.CurrentUser;
import br.com.bicoja.users.dto.AccountStatusResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
@RequestMapping("/api/me")
public class DocumentController {

    private final DocumentService documentService;
    private final UserService userService;

    public DocumentController(DocumentService documentService, UserService userService) {
        this.documentService = documentService;
        this.userService = userService;
    }

    @PostMapping("/documents/{type}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void upload(@PathVariable DocumentType type, @RequestParam("file") MultipartFile file) {
        documentService.upload(CurrentUser.id(), type, file);
    }

    @GetMapping("/status")
    public AccountStatusResponse status() {
        UUID userId = CurrentUser.id();
        User user = userService.get(userId);

        return new AccountStatusResponse(user.getStatus(), user.getRejectionReason(), userService.canUseApp(user),
                documentService.list(userId).stream().map(UserDocument::getType).toList());
    }
}

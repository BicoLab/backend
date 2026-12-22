package br.com.bicoja.files;

import br.com.bicoja.shared.error.ApiException;
import br.com.bicoja.shared.security.CurrentUser;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/files")
public class FileController {

    private final FileStorage storage;
    private final FileAccessPolicy accessPolicy;

    public FileController(FileStorage storage, FileAccessPolicy accessPolicy) {
        this.storage = storage;
        this.accessPolicy = accessPolicy;
    }

    @GetMapping("/{key}")
    public ResponseEntity<Resource> get(@PathVariable String key) {
        if (!accessPolicy.canRead(CurrentUser.id(), CurrentUser.isAdmin(), key)) {
            throw ApiException.forbidden("Você não tem acesso a este arquivo");
        }
        StoredFile file = storage.load(key);

        return ResponseEntity.ok().contentType(MediaType.parseMediaType(file.contentType())).body(file.resource());
    }
}

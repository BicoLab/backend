package br.com.bicoja.files;

import org.springframework.core.io.Resource;

public record StoredFile(
        Resource resource,

        String contentType) {
}

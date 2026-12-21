package br.com.bicoja.files;

import org.springframework.web.multipart.MultipartFile;

/** Where uploaded photos live. The demo keeps them on the local disk; S3 or Azure Blob can replace it. */
public interface FileStorage {

    long MAX_SIZE_BYTES = 5L * 1024 * 1024;

    /** Validates the file (JPEG or PNG, at most 5 MB), stores it and returns a random key. */
    String save(MultipartFile file);

    StoredFile load(String key);
}

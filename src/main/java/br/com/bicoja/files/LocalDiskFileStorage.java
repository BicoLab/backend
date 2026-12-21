package br.com.bicoja.files;

import br.com.bicoja.shared.error.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.UUID;
import java.util.regex.Pattern;

@Component
public class LocalDiskFileStorage implements FileStorage {

    private static final byte[] JPEG_SIGNATURE = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final Pattern KEY = Pattern.compile("[0-9a-f-]{36}\\.(jpg|png)");

    private final Path dir;

    public LocalDiskFileStorage(@Value("${bicoja.uploads-dir}") Path dir) {
        this.dir = dir;
    }

    @Override
    public String save(MultipartFile file) {
        if (file.getSize() > MAX_SIZE_BYTES) {
            throw ApiException.badRequest("Arquivo maior que 5 MB");
        }
        String extension = extensionFromContent(file);
        String key = UUID.randomUUID() + "." + extension;
        try {
            Files.createDirectories(dir);
            file.transferTo(dir.resolve(key));
        } catch (IOException e) {
            throw new UncheckedIOException("Could not store upload", e);
        }

        return key;
    }

    @Override
    public StoredFile load(String key) {
        Path path = dir.resolve(key);
        if (!KEY.matcher(key).matches() || !Files.isRegularFile(path)) {
            throw ApiException.notFound("Arquivo não encontrado");
        }
        String contentType = key.endsWith(".png") ? "image/png" : "image/jpeg";

        return new StoredFile(new FileSystemResource(path), contentType);
    }

    /** Trusts the file's first bytes, never the name or the Content-Type header the client sent. */
    private static String extensionFromContent(MultipartFile file) {
        byte[] head;
        try (InputStream in = file.getInputStream()) {
            head = in.readNBytes(PNG_SIGNATURE.length);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read upload", e);
        }
        if (startsWith(head, JPEG_SIGNATURE)) {
            return "jpg";
        }
        if (startsWith(head, PNG_SIGNATURE)) {
            return "png";
        }
        throw ApiException.badRequest("Envie uma foto em JPEG ou PNG");
    }

    private static boolean startsWith(byte[] bytes, byte[] prefix) {
        return bytes.length >= prefix.length && Arrays.equals(bytes, 0, prefix.length, prefix, 0, prefix.length);
    }
}

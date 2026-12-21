package br.com.bicoja.files;

import br.com.bicoja.TestData;
import br.com.bicoja.shared.error.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LocalDiskFileStorageTest {

    @TempDir
    Path dir;

    private LocalDiskFileStorage storage;

    @BeforeEach
    void setUp() {
        storage = new LocalDiskFileStorage(dir);
    }

    @Test
    void save_png_thenLoad_returnsSameBytes() throws IOException {
        byte[] png = TestData.png();

        String key = storage.save(new MockMultipartFile("file", "selfie.png", "image/png", png));
        StoredFile stored = storage.load(key);

        assertArrayEquals(png, stored.resource().getContentAsByteArray());
        assertEquals("image/png", stored.contentType());
    }

    @Test
    void save_jpeg_withWrongContentTypeHeader_isAcceptedByItsBytes() throws IOException {
        String key = storage.save(new MockMultipartFile("file", "rg", "application/octet-stream", TestData.jpeg()));

        assertEquals("image/jpeg", storage.load(key).contentType());
    }

    @Test
    void save_pdf_throwsBadRequest() throws IOException {
        ApiException e = assertThrows(ApiException.class,
                () -> storage.save(new MockMultipartFile("file", "rg.pdf", "application/pdf", TestData.pdf())));

        assertEquals(HttpStatus.BAD_REQUEST, e.getStatus());
        assertEquals("Envie uma foto em JPEG ou PNG", e.getMessage());
        assertEquals(0, countFiles());
    }

    @Test
    void save_pdfNamedAsPng_throwsBadRequest() {
        ApiException e = assertThrows(ApiException.class,
                () -> storage.save(new MockMultipartFile("file", "rg.png", "image/png", TestData.pdf())));

        assertEquals("Envie uma foto em JPEG ou PNG", e.getMessage());
    }

    @Test
    void save_over5mb_throwsBadRequest() throws IOException {
        ApiException e = assertThrows(ApiException.class,
                () -> storage.save(new MockMultipartFile("file", "big.png", "image/png", TestData.pngOver5mb())));

        assertEquals(HttpStatus.BAD_REQUEST, e.getStatus());
        assertEquals("Arquivo maior que 5 MB", e.getMessage());
        assertEquals(0, countFiles());
    }

    @Test
    void load_keyWithPathTraversal_throwsNotFound() {
        ApiException e = assertThrows(ApiException.class, () -> storage.load("../../etc/passwd"));

        assertEquals(HttpStatus.NOT_FOUND, e.getStatus());
    }

    private long countFiles() throws IOException {
        try (var files = Files.list(dir)) {
            return files.count();
        }
    }
}

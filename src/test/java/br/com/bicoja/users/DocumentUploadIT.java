package br.com.bicoja.users;

import br.com.bicoja.IntegrationTest;
import br.com.bicoja.TestData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DocumentUploadIT extends IntegrationTest {

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void uploadRgAndSelfie_movesToPendingReview_andCanUseApp() throws Exception {
        String token = registerAndLogin(TestData.email());

        upload(token, "RG", TestData.jpeg()).andExpect(status().isNoContent());
        upload(token, "SELFIE", TestData.png()).andExpect(status().isNoContent());

        mvc.perform(get("/api/me/status").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING_REVIEW"))
                .andExpect(jsonPath("$.canUseApp").value(true))
                .andExpect(jsonPath("$.documents", containsInAnyOrder("RG", "SELFIE")));
        mvc.perform(get("/api/me").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.status").value("PENDING_REVIEW"))
                .andExpect(jsonPath("$.canUseApp").value(true));
    }

    @Test
    void uploadCnhAndSelfie_alsoMovesToPendingReview() throws Exception {
        String token = registerAndLogin(TestData.email());

        upload(token, "CNH", TestData.jpeg()).andExpect(status().isNoContent());
        upload(token, "SELFIE", TestData.jpeg()).andExpect(status().isNoContent());

        mvc.perform(get("/api/me/status").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.status").value("PENDING_REVIEW"));
    }

    @Test
    void uploadOnlySelfie_staysPendingDocuments_andCannotUseApp() throws Exception {
        String token = registerAndLogin(TestData.email());

        upload(token, "SELFIE", TestData.png()).andExpect(status().isNoContent());

        mvc.perform(get("/api/me/status").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.status").value("PENDING_DOCUMENTS"))
                .andExpect(jsonPath("$.canUseApp").value(false))
                .andExpect(jsonPath("$.documents", containsInAnyOrder("SELFIE")));
    }

    @Test
    void uploadSameTypeTwice_replacesTheDocument() throws Exception {
        String email = TestData.email();
        String token = registerAndLogin(email);

        upload(token, "SELFIE", TestData.png()).andExpect(status().isNoContent());
        upload(token, "SELFIE", TestData.jpeg()).andExpect(status().isNoContent());

        Integer count = jdbc.queryForObject("""
                select count(*) from user_documents d join users u on u.id = d.user_id where u.email = ?
                """, Integer.class, email);
        org.junit.jupiter.api.Assertions.assertEquals(1, count);
    }

    @Test
    void upload_pdf_returns400() throws Exception {
        String token = registerAndLogin(TestData.email());

        upload(token, "RG", TestData.pdf())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Envie uma foto em JPEG ou PNG"));

        mvc.perform(get("/api/me/status").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.documents", empty()));
    }

    @Test
    void upload_over5mb_returns400() throws Exception {
        String token = registerAndLogin(TestData.email());

        upload(token, "SELFIE", TestData.pngOver5mb())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Arquivo maior que 5 MB"));

        mvc.perform(get("/api/me/status").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.documents", empty()));
    }

    @Test
    void upload_unknownType_returns400() throws Exception {
        String token = registerAndLogin(TestData.email());

        upload(token, "PASSAPORTE", TestData.png()).andExpect(status().isBadRequest());
    }

    @Test
    void getFile_ownDocument_returnsBytes() throws Exception {
        String email = TestData.email();
        String token = registerAndLogin(email);
        byte[] png = TestData.png();
        upload(token, "SELFIE", png).andExpect(status().isNoContent());

        mvc.perform(get("/api/files/" + fileKeyOf(email)).header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(png));
    }

    @Test
    void getFile_ofAnotherUser_returns403() throws Exception {
        String ownerEmail = TestData.email();
        String owner = registerAndLogin(ownerEmail);
        upload(owner, "SELFIE", TestData.png()).andExpect(status().isNoContent());
        String stranger = registerAndLogin(TestData.email());

        mvc.perform(get("/api/files/" + fileKeyOf(ownerEmail)).header("Authorization", bearer(stranger)))
                .andExpect(status().isForbidden());
    }

    private ResultActions upload(String token, String type, byte[] bytes) throws Exception {
        return mvc.perform(multipart("/api/me/documents/" + type)
                .file(new MockMultipartFile("file", "foto", "image/jpeg", bytes))
                .header("Authorization", bearer(token)));
    }

    private String fileKeyOf(String email) {
        return jdbc.queryForObject("""
                select d.file_key from user_documents d join users u on u.id = d.user_id where u.email = ?
                """, String.class, email);
    }
}

package br.com.bicoja.admin;

import br.com.bicoja.IntegrationTest;
import br.com.bicoja.TestData;
import br.com.bicoja.users.UserStatus;
import br.com.bicoja.users.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

import java.util.UUID;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminUserIT extends IntegrationTest {

    @Autowired
    UserService userService;

    @Test
    void approve_pendingReviewUser_becomesApproved() throws Exception {
        String admin = adminToken();
        String email = TestData.email();
        UUID id = insertUser(email, UserStatus.PENDING_REVIEW, false);

        mvc.perform(post("/api/admin/users/" + id + "/approve").header("Authorization", bearer(admin)))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/me/status").header("Authorization", bearer(login(email))))
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.canUseApp").value(true));
    }

    @Test
    void reject_withReason_userSeesReasonInStatus_andCannotUseApp() throws Exception {
        String admin = adminToken();
        String email = TestData.email();
        UUID id = insertUser(email, UserStatus.PENDING_REVIEW, false);

        reject(admin, id, "A selfie está escura").andExpect(status().isNoContent());

        mvc.perform(get("/api/me/status").header("Authorization", bearer(login(email))))
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.rejectionReason").value("A selfie está escura"))
                .andExpect(jsonPath("$.canUseApp").value(false));
    }

    @Test
    void reject_approvedUser_isAllowed() throws Exception {
        String admin = adminToken();
        UUID id = insertUser(TestData.email(), UserStatus.APPROVED, false);

        reject(admin, id, "Documento ilegível").andExpect(status().isNoContent());
    }

    @Test
    void reject_thenResendDocuments_backToPendingReview() throws Exception {
        String admin = adminToken();
        String email = TestData.email();
        UUID id = insertUser(email, UserStatus.PENDING_REVIEW, false);
        reject(admin, id, "A selfie está escura").andExpect(status().isNoContent());
        String token = login(email);

        upload(token, "RG");
        upload(token, "SELFIE");

        mvc.perform(get("/api/me/status").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.status").value("PENDING_REVIEW"))
                .andExpect(jsonPath("$.rejectionReason").doesNotExist())
                .andExpect(jsonPath("$.canUseApp").value(true));
    }

    @Test
    void reject_withoutReason_returns400() throws Exception {
        String admin = adminToken();
        UUID id = insertUser(TestData.email(), UserStatus.PENDING_REVIEW, false);

        reject(admin, id, "  ").andExpect(status().isBadRequest());
        reject(admin, id, null).andExpect(status().isBadRequest());

        mvc.perform(get("/api/admin/users/" + id).header("Authorization", bearer(admin)))
                .andExpect(jsonPath("$.status").value("PENDING_REVIEW"));
    }

    @Test
    void reject_userNotReviewable_returns409() throws Exception {
        String admin = adminToken();
        UUID id = insertUser(TestData.email(), UserStatus.PENDING_DOCUMENTS, false);

        reject(admin, id, "Motivo").andExpect(status().isConflict());
    }

    @Test
    void approve_userNotPendingReview_returns409() throws Exception {
        String admin = adminToken();
        UUID approved = insertUser(TestData.email(), UserStatus.APPROVED, false);
        UUID noDocuments = insertUser(TestData.email(), UserStatus.PENDING_DOCUMENTS, false);

        mvc.perform(post("/api/admin/users/" + approved + "/approve").header("Authorization", bearer(admin)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Este cadastro não está aguardando conferência"));
        mvc.perform(post("/api/admin/users/" + noDocuments + "/approve").header("Authorization", bearer(admin)))
                .andExpect(status().isConflict());
    }

    @Test
    void approve_unknownUser_returns404() throws Exception {
        mvc.perform(post("/api/admin/users/" + UUID.randomUUID() + "/approve")
                        .header("Authorization", bearer(adminToken())))
                .andExpect(status().isNotFound());
    }

    @Test
    void adminEndpoint_withUserToken_returns403() throws Exception {
        String user = activeUserToken(TestData.email());
        UUID id = insertUser(TestData.email(), UserStatus.PENDING_REVIEW, false);

        mvc.perform(get("/api/admin/users").header("Authorization", bearer(user))).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/users/" + id).header("Authorization", bearer(user))).andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/users/" + id + "/approve").header("Authorization", bearer(user)))
                .andExpect(status().isForbidden());
        reject(user, id, "Motivo").andExpect(status().isForbidden());
    }

    @Test
    void adminEndpoint_withoutToken_returns401() throws Exception {
        mvc.perform(get("/api/admin/users")).andExpect(status().isUnauthorized());
    }

    @Test
    void list_filterByStatus_returnsOnlyThatStatus() throws Exception {
        String admin = adminToken();
        UUID rejected = insertUser(TestData.email(), UserStatus.REJECTED, false);
        insertUser(TestData.email(), UserStatus.APPROVED, false);

        mvc.perform(get("/api/admin/users").param("status", "REJECTED").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].status", everyItem(is("REJECTED"))))
                .andExpect(jsonPath("$.content[*].id", hasItem(rejected.toString())))
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.size").value(20));
    }

    @Test
    void list_returnsSummaryFields() throws Exception {
        String admin = adminToken();
        String email = TestData.email();
        UUID id = insertUser(email, UserStatus.PENDING_DOCUMENTS, false);
        String token = login(email);
        upload(token, "CNH");

        mvc.perform(get("/api/admin/users").param("status", "PENDING_DOCUMENTS").param("size", "100")
                        .header("Authorization", bearer(admin)))
                .andExpect(jsonPath("$.content[?(@.id=='%s')].name".formatted(id)).value("Maria Aparecida Souza"))
                .andExpect(jsonPath("$.content[?(@.id=='%s')].neighborhood".formatted(id)).value("Boa Esperança"))
                .andExpect(jsonPath("$.content[?(@.id=='%s')].documentType".formatted(id)).value("CNH"))
                .andExpect(jsonPath("$.content[?(@.id=='%s')].canWork".formatted(id)).value(false))
                .andExpect(jsonPath("$.content[?(@.id=='%s')].age".formatted(id)).isNotEmpty())
                .andExpect(jsonPath("$.content[?(@.id=='%s')].documentsSentAt".formatted(id)).isNotEmpty());
    }

    @Test
    void list_excludesAdmins() throws Exception {
        String admin = adminToken();
        UUID otherAdmin = insertUser(TestData.email(), UserStatus.APPROVED, true);

        mvc.perform(get("/api/admin/users").param("size", "100").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.id=='%s')]".formatted(otherAdmin)).isEmpty());
    }

    @Test
    void requireActive_closedUser_returns403() throws Exception {
        UUID id = insertUser(TestData.email(), UserStatus.CLOSED, false);

        org.junit.jupiter.api.Assertions.assertEquals("Esta conta foi encerrada",
                org.junit.jupiter.api.Assertions.assertThrows(br.com.bicoja.shared.error.ApiException.class,
                        () -> userService.requireActive(id)).getMessage());
    }

    @Test
    void detail_showsDataAndDocumentLinks() throws Exception {
        String admin = adminToken();
        String email = TestData.email();
        UUID id = insertUser(email, UserStatus.PENDING_DOCUMENTS, false);
        String token = login(email);
        upload(token, "RG");
        upload(token, "SELFIE");

        mvc.perform(get("/api/admin/users/" + id).header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.birthDate").value("1990-05-20"))
                .andExpect(jsonPath("$.age").isNumber())
                .andExpect(jsonPath("$.address.city").value("Cuiabá"))
                .andExpect(jsonPath("$.status").value("PENDING_REVIEW"))
                .andExpect(jsonPath("$.canWork").value(false))
                .andExpect(jsonPath("$.documents[*].type", containsInAnyOrder("RG", "SELFIE")))
                .andExpect(jsonPath("$.documents[0].fileKey").isNotEmpty());
    }

    @Test
    void admin_canReadUserDocumentFile() throws Exception {
        String admin = adminToken();
        String email = TestData.email();
        insertUser(email, UserStatus.PENDING_DOCUMENTS, false);
        byte[] png = TestData.png();
        mvc.perform(multipart("/api/me/documents/SELFIE")
                        .file(new MockMultipartFile("file", "foto", "image/png", png))
                        .header("Authorization", bearer(login(email))))
                .andExpect(status().isNoContent());
        String key = db.queryForObject("""
                select d.file_key from user_documents d join users u on u.id = d.user_id where u.email = ?
                """, String.class, email);

        mvc.perform(get("/api/files/" + key).header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(content().bytes(png));
    }

    @Test
    void closedUser_cannotUseApp_andSeesReason() throws Exception {
        String email = TestData.email();
        String token = userTokenWithStatus(email, UserStatus.CLOSED);

        mvc.perform(get("/api/me/status").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.status").value("CLOSED"))
                .andExpect(jsonPath("$.canUseApp").value(false));
    }

    private ResultActions reject(String token, UUID id, String reason) throws Exception {
        String body = reason == null ? "{}" : "{\"reason\":\"%s\"}".formatted(reason);

        return mvc.perform(post("/api/admin/users/" + id + "/reject").header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private void upload(String token, String type) throws Exception {
        mvc.perform(multipart("/api/me/documents/" + type)
                        .file(new MockMultipartFile("file", "foto", "image/png", TestData.png()))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
    }
}

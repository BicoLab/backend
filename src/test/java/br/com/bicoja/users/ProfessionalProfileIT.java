package br.com.bicoja.users;

import br.com.bicoja.IntegrationTest;
import br.com.bicoja.TestData;
import br.com.bicoja.shared.error.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.util.UUID;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProfessionalProfileIT extends IntegrationTest {

    private static final String SKILLS = "\"pintura\",\"limpeza\"";
    private static final String DAYS = "\"SATURDAY\",\"MONDAY\"";

    @Autowired
    ProfessionalProfileService profiles;

    @Test
    void categories_listsTheElevenFromTheMigration() throws Exception {
        getAs(activeUserToken(TestData.email()), "/api/categories")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(11)))
                .andExpect(jsonPath("$[?(@.slug=='montagem-moveis')].name").value("Montagem de móveis"));
    }

    @Test
    void putProfile_thenMe_canWorkTrue() throws Exception {
        String token = activeUserToken(TestData.email());
        getAs(token, "/api/me").andExpect(jsonPath("$.canWork").value(false));

        putProfile(token, SKILLS, DAYS, 10)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.skills", contains("limpeza", "pintura")))
                .andExpect(jsonPath("$.availableDays", contains("MONDAY", "SATURDAY")));

        getAs(token, "/api/me").andExpect(jsonPath("$.canWork").value(true));
        getAs(token, "/api/me/professional-profile")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.skills", contains("limpeza", "pintura")))
                .andExpect(jsonPath("$.radiusKm").value(10))
                .andExpect(jsonPath("$.lat").value(-15.6))
                .andExpect(jsonPath("$.lng").value(-56.1))
                .andExpect(jsonPath("$.bio").value("Pinto casas"));
    }

    @Test
    void putProfile_twice_replacesTheFirst() throws Exception {
        String token = activeUserToken(TestData.email());
        putProfile(token, SKILLS, DAYS, 10).andExpect(status().isOk());

        putProfile(token, "\"pintura\",\"baba\"", "\"SUNDAY\"", 50).andExpect(status().isOk());

        getAs(token, "/api/me/professional-profile")
                .andExpect(jsonPath("$.skills", contains("baba", "pintura")))
                .andExpect(jsonPath("$.availableDays", contains("SUNDAY")))
                .andExpect(jsonPath("$.radiusKm").value(50));
    }

    @Test
    void putProfile_beforeSendingDocuments_isAllowed() throws Exception {
        String token = userTokenWithStatus(TestData.email(), UserStatus.PENDING_DOCUMENTS);

        putProfile(token, SKILLS, DAYS, 10).andExpect(status().isOk());
    }

    @Test
    void putProfile_noSkills_returns400() throws Exception {
        putProfile(activeUserToken(TestData.email()), "", DAYS, 10)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.skills").value("Marque pelo menos um serviço"));
    }

    @Test
    void putProfile_noDays_returns400() throws Exception {
        putProfile(activeUserToken(TestData.email()), SKILLS, "", 10)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.availableDays").value("Marque pelo menos um dia"));
    }

    @Test
    void putProfile_unknownCategory_returns400() throws Exception {
        String token = activeUserToken(TestData.email());

        putProfile(token, "\"pintura\",\"astronauta\"", DAYS, 10).andExpect(status().isBadRequest());

        getAs(token, "/api/me").andExpect(jsonPath("$.canWork").value(false));
    }

    @Test
    void putProfile_radiusOutOfRange_returns400() throws Exception {
        String token = activeUserToken(TestData.email());

        putProfile(token, SKILLS, DAYS, 0).andExpect(status().isBadRequest());
        putProfile(token, SKILLS, DAYS, 51).andExpect(status().isBadRequest());
    }

    @Test
    void putProfile_missingFields_returns400() throws Exception {
        putJson(activeUserToken(TestData.email()), "/api/me/professional-profile", "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.radiusKm").isNotEmpty())
                .andExpect(jsonPath("$.fields.lat").isNotEmpty())
                .andExpect(jsonPath("$.fields.lng").isNotEmpty());
    }

    @Test
    void putProfile_byAdmin_returns403() throws Exception {
        putProfile(adminToken(), SKILLS, DAYS, 10).andExpect(status().isForbidden());
    }

    @Test
    void getProfile_withoutProfile_returns404() throws Exception {
        getAs(activeUserToken(TestData.email()), "/api/me/professional-profile").andExpect(status().isNotFound());
    }

    @Test
    void requireProfile_withoutProfile_returns403() {
        UUID id = insertUser(TestData.email(), UserStatus.APPROVED, false);

        ApiException e = assertThrows(ApiException.class, () -> profiles.requireProfile(id));

        assertEquals(HttpStatus.FORBIDDEN, e.getStatus());
        assertEquals("Complete seu perfil de profissional para se candidatar", e.getMessage());
    }

    @Test
    void adminList_worksTrue_returnsOnlyUsersWithProfile() throws Exception {
        String admin = adminToken();
        String email = TestData.email();
        UUID worker = insertUser(email, UserStatus.APPROVED, false);
        UUID clientOnly = insertUser(TestData.email(), UserStatus.APPROVED, false);
        putProfile(login(email), SKILLS, DAYS, 10).andExpect(status().isOk());

        getAs(admin, "/api/admin/users?works=true&size=100")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].canWork", everyItem(is(true))))
                .andExpect(jsonPath("$.content[*].id", hasItem(worker.toString())))
                .andExpect(jsonPath("$.content[?(@.id=='%s')].skills[*]".formatted(worker),
                        contains("Limpeza", "Pintura")));
        getAs(admin, "/api/admin/users?works=false&status=APPROVED&size=100")
                .andExpect(jsonPath("$.content[*].canWork", everyItem(is(false))))
                .andExpect(jsonPath("$.content[*].id", hasItem(clientOnly.toString())))
                .andExpect(jsonPath("$.content[*].id", not(hasItem(worker.toString()))));
        getAs(admin, "/api/admin/users?size=100")
                .andExpect(jsonPath("$.content[*].id", hasItems(worker.toString(), clientOnly.toString())));
        getAs(admin, "/api/admin/users/" + worker)
                .andExpect(jsonPath("$.canWork").value(true))
                .andExpect(jsonPath("$.skills", contains("Limpeza", "Pintura")));
    }

    @Test
    void publicProfile_neverShowsCpfPhoneEmailOrAddress() throws Exception {
        String email = TestData.email();
        UUID id = insertUser(email, UserStatus.APPROVED, false);
        db.update("update users set created_at = '2026-10-01T02:00:00Z' where id = ?", id);
        String cpf = db.queryForObject("select cpf from users where id = ?", String.class, id);
        String token = login(email);
        putProfile(token, SKILLS, DAYS, 10).andExpect(status().isOk());
        putSocial(token, "https://www.linkedin.com/in/maria-souza/", "@maria.souza").andExpect(status().isNoContent());

        getAs(activeUserToken(TestData.email()), "/api/users/" + id + "/profile")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Maria Aparecida Souza"))
                .andExpect(jsonPath("$.neighborhood").value("Boa Esperança"))
                .andExpect(jsonPath("$.memberSince").value("2026-09"))
                .andExpect(jsonPath("$.skills", contains("Limpeza", "Pintura")))
                .andExpect(jsonPath("$.linkedinUser").value("maria-souza"))
                .andExpect(jsonPath("$.instagramUser").value("maria.souza"))
                .andExpect(jsonPath("$.asProfessional.count").value(0))
                .andExpect(jsonPath("$.asClient.count").value(0))
                .andExpect(jsonPath("$.keys()", hasSize(9)))
                .andExpect(content().string(not(containsString(cpf))))
                .andExpect(content().string(not(containsString("65999887766"))))
                .andExpect(content().string(not(containsString(email))))
                .andExpect(content().string(not(containsString("Avenida"))))
                .andExpect(content().string(not(containsString("78043000"))));
    }

    @Test
    void publicProfile_unknownUserOrAdmin_returns404() throws Exception {
        String token = activeUserToken(TestData.email());
        UUID admin = insertUser(TestData.email(), UserStatus.APPROVED, true);

        getAs(token, "/api/users/" + UUID.randomUUID() + "/profile").andExpect(status().isNotFound());
        getAs(token, "/api/users/" + admin + "/profile").andExpect(status().isNotFound());
    }

    @Test
    void putSocial_blank_removesTheLinks() throws Exception {
        String email = TestData.email();
        UUID id = insertUser(email, UserStatus.APPROVED, false);
        String token = login(email);
        putSocial(token, "maria-souza", "maria").andExpect(status().isNoContent());

        putSocial(token, "", "").andExpect(status().isNoContent());

        getAs(token, "/api/users/" + id + "/profile")
                .andExpect(jsonPath("$.linkedinUser").value(nullValue()))
                .andExpect(jsonPath("$.instagramUser").value(nullValue()))
                .andExpect(jsonPath("$.skills", hasSize(0)));
    }

    @Test
    void putSocial_invalidName_returns400() throws Exception {
        putSocial(activeUserToken(TestData.email()), "jo", "maria").andExpect(status().isBadRequest());
    }

    private ResultActions getAs(String token, String path) throws Exception {
        return mvc.perform(get(path).header("Authorization", bearer(token)));
    }

    private ResultActions putProfile(String token, String skills, String days, int radiusKm) throws Exception {
        return putJson(token, "/api/me/professional-profile", """
                {"skills":[%s],"radiusKm":%d,"lat":-15.6,"lng":-56.1,"availableDays":[%s],"bio":"Pinto casas"}
                """.formatted(skills, radiusKm, days));
    }

    private ResultActions putSocial(String token, String linkedin, String instagram) throws Exception {
        return putJson(token, "/api/me/social",
                "{\"linkedin\":\"%s\",\"instagram\":\"%s\"}".formatted(linkedin, instagram));
    }

    private ResultActions putJson(String token, String path, String body) throws Exception {
        return mvc.perform(put(path).header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }
}

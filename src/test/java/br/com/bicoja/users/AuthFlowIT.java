package br.com.bicoja.users;

import br.com.bicoja.IntegrationTest;
import br.com.bicoja.TestData;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.time.LocalDate;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthFlowIT extends IntegrationTest {

    @Test
    void register_thenLogin_thenMe_returnsPendingDocuments() throws Exception {
        String email = TestData.email();
        register(TestData.registerJson(email, TestData.cpf()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_DOCUMENTS"));

        String token = login(email, "senha-segura-123");

        mvc.perform(get("/api/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.status").value("PENDING_DOCUMENTS"))
                .andExpect(jsonPath("$.canWork").value(false))
                .andExpect(jsonPath("$.admin").value(false));
    }

    @Test
    void me_returnsMaskedCpfBirthDateAndAddress() throws Exception {
        String cpf = TestData.cpf();

        getAs(tokenOfNewUser(cpf), "/api/me")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cpfMasked")
                        .value("***." + cpf.substring(3, 6) + "." + cpf.substring(6, 9) + "-**"))
                .andExpect(jsonPath("$.birthDate").value("1990-05-20"))
                .andExpect(jsonPath("$.address.cep").value("78043-000"))
                .andExpect(jsonPath("$.address.street").value("Avenida Fernando Corrêa da Costa"))
                .andExpect(jsonPath("$.address.number").value("1200"))
                .andExpect(jsonPath("$.address.complement").value("Casa 2"))
                .andExpect(jsonPath("$.address.neighborhood").value("Boa Esperança"))
                .andExpect(jsonPath("$.address.city").value("Cuiabá"))
                .andExpect(jsonPath("$.address.state").value("MT"));
    }

    @Test
    void me_neverReturnsFullCpf() throws Exception {
        String cpf = TestData.cpf();

        getAs(tokenOfNewUser(cpf), "/api/me")
                .andExpect(jsonPath("$.cpf").doesNotExist())
                .andExpect(content().string(not(containsString(cpf))))
                .andExpect(content().string(not(containsString(TestData.formatCpf(cpf)))));
    }

    @Test
    void register_emailIsCaseInsensitive() throws Exception {
        String email = TestData.email();
        register(TestData.registerJson(email.toUpperCase(), TestData.cpf())).andExpect(status().isCreated());
        login(email, "senha-segura-123");
    }

    @Test
    void register_under18_returns422() throws Exception {
        LocalDate seventeen = LocalDate.now().minusYears(17);
        register(TestData.registerJson(TestData.email(), TestData.cpf(), seventeen))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("É preciso ter 18 anos ou mais para usar o app."));
    }

    @Test
    void register_invalidCpf_returns400() throws Exception {
        register(TestData.registerJson(TestData.email(), "529.982.247-24"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("CPF inválido"));
    }

    @Test
    void register_missingFields_returns400WithFieldErrors() throws Exception {
        register("{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.email").exists())
                .andExpect(jsonPath("$.fields.password").exists());
    }

    @Test
    void register_duplicateCpfDifferentFormatting_returns409() throws Exception {
        String cpf = TestData.cpf();
        register(TestData.registerJson(TestData.email(), cpf)).andExpect(status().isCreated());
        register(TestData.registerJson(TestData.email(), TestData.formatCpf(cpf)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("CPF já cadastrado"));
    }

    @Test
    void register_duplicateEmail_returns409() throws Exception {
        String email = TestData.email();
        register(TestData.registerJson(email, TestData.cpf())).andExpect(status().isCreated());
        register(TestData.registerJson(email, TestData.cpf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("E-mail já cadastrado"));
    }

    @Test
    void login_wrongPassword_returns401() throws Exception {
        String email = TestData.email();
        register(TestData.registerJson(email, TestData.cpf())).andExpect(status().isCreated());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"errada-123\"}".formatted(email)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("E-mail ou senha incorretos"));
    }

    @Test
    void login_unknownEmail_returns401() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"qualquer-123\"}".formatted(TestData.email())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("E-mail ou senha incorretos"));
    }

    @Test
    void me_withoutToken_returns401() throws Exception {
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void me_withForgedToken_returns401() throws Exception {
        String forged = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjMifQ.c2lnbmF0dXJh";
        mvc.perform(get("/api/me").header("Authorization", "Bearer " + forged))
                .andExpect(status().isUnauthorized());
    }

    private org.springframework.test.web.servlet.ResultActions register(String json) throws Exception {
        return mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private String tokenOfNewUser(String cpf) throws Exception {
        String email = TestData.email();
        register(TestData.registerJson(email, cpf)).andExpect(status().isCreated());

        return login(email);
    }

    private String login(String email, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }
}

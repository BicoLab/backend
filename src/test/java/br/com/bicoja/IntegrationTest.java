package br.com.bicoja;

import com.jayway.jsonpath.JsonPath;
import br.com.bicoja.payments.PaymentService;
import br.com.bicoja.users.UserStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base class for tests that run the whole app against a real PostgreSQL.
 * <p>
 * By default one Testcontainers PostgreSQL is shared by every test class (started once per JVM).
 * Without Docker, set {@code TEST_DB_URL}, {@code TEST_DB_USER} and {@code TEST_DB_PASSWORD}
 * to run against an existing database instead.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class IntegrationTest {

    private static final String EXTERNAL_DB_URL = System.getenv("TEST_DB_URL");

    static final PostgreSQLContainer POSTGRES = EXTERNAL_DB_URL == null ? startContainer() : null;

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected JdbcTemplate db;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private PaymentService payments;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        if (POSTGRES == null) {
            registry.add("spring.datasource.url", () -> EXTERNAL_DB_URL);
            registry.add("spring.datasource.username", () -> System.getenv("TEST_DB_USER"));
            registry.add("spring.datasource.password", () -> System.getenv("TEST_DB_PASSWORD"));
        } else {
            registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
            registry.add("spring.datasource.username", POSTGRES::getUsername);
            registry.add("spring.datasource.password", POSTGRES::getPassword);
        }
    }

    /** Signs up a new user (status PENDING_DOCUMENTS) through the API and returns their token. */
    protected String registerAndLogin(String email) throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(TestData.registerJson(email, TestData.cpf())))
                .andExpect(status().isCreated());

        return login(email);
    }

    /** Inserts an administrator straight into the database and returns their token. */
    protected String adminToken() throws Exception {
        String email = TestData.email();
        insertUser(email, UserStatus.APPROVED, true);

        return login(email);
    }

    /** Inserts an APPROVED user straight into the database and returns their token. */
    protected String activeUserToken(String email) throws Exception {
        return userTokenWithStatus(email, UserStatus.APPROVED);
    }

    protected String userTokenWithStatus(String email, UserStatus status) throws Exception {
        insertUser(email, status, false);

        return login(email);
    }

    /** Inserts a user with a random CPF and returns their id. */
    protected UUID insertUser(String email, UserStatus status, boolean admin) {
        UUID id = UUID.randomUUID();
        db.update("""
                insert into users (id, is_admin, name, cpf, birth_date, phone, email, password_hash,
                    address_cep, address_street, address_number, address_neighborhood, address_city, address_state,
                    status, created_at)
                values (?, ?, 'Maria Aparecida Souza', ?, '1990-05-20', '65999887766', ?, ?,
                    '78043000', 'Avenida Fernando Corrêa da Costa', '1200', 'Boa Esperança', 'Cuiabá', 'MT',
                    ?, now())
                """, id, admin, TestData.cpf(), email, passwordEncoder.encode(TestData.PASSWORD), status.name());

        return id;
    }

    protected String login(String email) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, TestData.PASSWORD)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        return JsonPath.read(body, "$.token");
    }

    protected ResultActions getAs(String token, String path) throws Exception {
        return mvc.perform(get(path).header("Authorization", bearer(token)));
    }

    protected ResultActions postAs(String token, String path, String body) throws Exception {
        return mvc.perform(post(path).header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    /** Gives the account a professional profile (painting, every day) in the center of Cuiabá. */
    protected void addProfile(String token) throws Exception {
        mvc.perform(put("/api/me/professional-profile").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"skills":["pintura"],"radiusKm":10,"lat":-15.6,"lng":-56.1,
                                 "availableDays":["MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY","SATURDAY","SUNDAY"],
                                 "bio":null}
                                """))
                .andExpect(status().isOk());
    }

    /** An APPROVED user who can apply to jobs. */
    protected String professionalToken() throws Exception {
        String token = activeUserToken(TestData.email());
        addProfile(token);

        return token;
    }

    /** Posts a job about 2.2 km from the place of {@link #addProfile} and returns its id. */
    protected String openJob(String clientToken) throws Exception {
        return openJob(clientToken, "220");
    }

    private String openJob(String clientToken, String price) throws Exception {
        Instant start = Instant.now().plus(2, ChronoUnit.DAYS);
        String body = postAs(clientToken, "/api/jobs", """
                {"categorySlug":"pintura","title":"Pintura do muro da frente","description":"Muro de 12 metros",
                 "tasks":[],"startsAt":"%s","deadlineAt":"%s","addressText":"Rua Rui Barbosa, 210",
                 "neighborhood":"Popular","lat":-15.62,"lng":-56.1,"price":%s}
                """.formatted(start, start.plus(5, ChronoUnit.HOURS), price))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        return JsonPath.read(body, "$.id");
    }

    /** Applies to the job with a first message and returns the id of the conversation. */
    protected String applyTo(String jobId, String professionalToken) throws Exception {
        String body = postAs(professionalToken, "/api/jobs/" + jobId + "/apply", "{\"message\":\"Posso fazer sábado\"}")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        return JsonPath.read(body, "$.conversationId");
    }

    /** A job the professional was hired and paid for; it starts in two days. Returns its id. */
    protected String hiredJob(String clientToken, String professionalToken) throws Exception {
        return hiredJob(clientToken, professionalToken, "220");
    }

    protected String hiredJob(String clientToken, String professionalToken, String price) throws Exception {
        String jobId = openJob(clientToken, price);
        applyTo(jobId, professionalToken);
        String applicationId = db.queryForObject("select id from job_applications where job_id = ?", String.class,
                UUID.fromString(jobId));
        String pix = postAs(clientToken, "/api/jobs/" + jobId + "/hire/" + applicationId, "")
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        payments.markPaid(UUID.fromString(JsonPath.read(pix, "$.paymentId")));

        return jobId;
    }

    /** The id of the account the token belongs to. */
    protected UUID idOf(String token) throws Exception {
        String body = getAs(token, "/api/me").andReturn().getResponse().getContentAsString();

        return UUID.fromString(JsonPath.read(body, "$.id"));
    }

    protected static String bearer(String token) {
        return "Bearer " + token;
    }

    private static PostgreSQLContainer startContainer() {
        PostgreSQLContainer container = new PostgreSQLContainer("postgres:17");
        container.start();

        return container;
    }
}

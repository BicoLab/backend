package br.com.bicoja.jobs;

import br.com.bicoja.IntegrationTest;
import br.com.bicoja.TestData;
import br.com.bicoja.notifications.NotificationSender;
import br.com.bicoja.users.UserStatus;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

import java.sql.Timestamp;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static br.com.bicoja.shared.TimeConfig.CUIABA;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class JobIT extends IntegrationTest {

    /** Degrees of latitude in one kilometer. */
    private static final double KM = 1 / 111.195;

    private static final String EVERY_DAY = """
            "MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY","SATURDAY","SUNDAY\"""";

    @MockitoBean
    NotificationSender notifications;

    /** Each test works around its own random point, so jobs left by other tests are never nearby. */
    private double lat;
    private double lng;

    @BeforeEach
    void pickPlace() {
        lat = ThreadLocalRandom.current().nextDouble(-60, 60);
        lng = ThreadLocalRandom.current().nextDouble(-170, 170);
    }

    @Test
    void create_returnsTheJobDetail() throws Exception {
        createJob(activeUserToken(TestData.email()), new JobData())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code", matchesPattern("S-2\\d{4}")))
                .andExpect(jsonPath("$.title").value("Pintura do muro da frente"))
                .andExpect(jsonPath("$.category.slug").value("pintura"))
                .andExpect(jsonPath("$.category.name").value("Pintura"))
                .andExpect(jsonPath("$.tasks", contains("Lixar", "Pintar duas demãos")))
                .andExpect(jsonPath("$.price").value(220.0))
                .andExpect(content().string(containsString("\"price\":220.00")))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.myRole").value("CLIENT"))
                .andExpect(jsonPath("$.addressText").value("Rua Rui Barbosa, 210"))
                .andExpect(jsonPath("$.client.name").value("Maria S."))
                .andExpect(jsonPath("$.hiredProfessional").value(nullValue()))
                .andExpect(jsonPath("$.applicantsCount").value(0))
                .andExpect(jsonPath("$.keys()", hasSize(24)));
    }

    @Test
    void create_byPendingDocumentsUser_returns403() throws Exception {
        createJob(userTokenWithStatus(TestData.email(), UserStatus.PENDING_DOCUMENTS), new JobData())
                .andExpect(status().isForbidden());
    }

    @Test
    void create_byPendingReviewUser_returns201() throws Exception {
        createJob(userTokenWithStatus(TestData.email(), UserStatus.PENDING_REVIEW), new JobData())
                .andExpect(status().isCreated());
    }

    @Test
    void create_byRejectedUser_returns403() throws Exception {
        createJob(userTokenWithStatus(TestData.email(), UserStatus.REJECTED), new JobData())
                .andExpect(status().isForbidden());
    }

    @Test
    void create_byAdmin_returns403() throws Exception {
        createJob(adminToken(), new JobData()).andExpect(status().isForbidden());
    }

    @Test
    void create_deadlineBeforeStart_returns400() throws Exception {
        JobData job = new JobData();
        job.deadlineAt = job.startsAt.minusSeconds(1);

        createJob(activeUserToken(TestData.email()), job).andExpect(status().isBadRequest());
    }

    @Test
    void create_startInThePast_returns400() throws Exception {
        JobData job = new JobData();
        job.startsAt = Instant.now().minusSeconds(60);

        createJob(activeUserToken(TestData.email()), job).andExpect(status().isBadRequest());
    }

    @Test
    void create_priceZero_returns400() throws Exception {
        JobData job = new JobData();
        job.price = "0";

        createJob(activeUserToken(TestData.email()), job)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.price").isNotEmpty());
    }

    @Test
    void create_unknownCategory_returns400() throws Exception {
        JobData job = new JobData();
        job.category = "astronauta";

        createJob(activeUserToken(TestData.email()), job).andExpect(status().isBadRequest());
    }

    @Test
    void create_missingFields_returns400() throws Exception {
        postAs(activeUserToken(TestData.email()), "/api/jobs", "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.keys()", hasSize(10)));
    }

    @Test
    void create_notifiesOnlyMatchingActiveProfessionals() throws Exception {
        UUID matching = worker(UserStatus.APPROVED, "pintura", EVERY_DAY, 10);
        UUID otherSkill = worker(UserStatus.APPROVED, "limpeza", EVERY_DAY, 10);
        UUID otherDay = worker(UserStatus.APPROVED, "pintura", "\"MONDAY\"", 10);
        UUID tooFar = worker(UserStatus.APPROVED, "pintura", EVERY_DAY, 3);
        UUID rejected = worker(UserStatus.REJECTED, "pintura", EVERY_DAY, 10);
        String clientEmail = TestData.email();
        UUID client = insertUser(clientEmail, UserStatus.APPROVED, false);
        String clientToken = login(clientEmail);
        putProfile(clientToken, "pintura", EVERY_DAY, 10);
        JobData job = new JobData();
        job.lat = lat + 5 * KM;
        job.startsAt = next(DayOfWeek.SATURDAY, 8);

        createJob(clientToken, job).andExpect(status().isCreated());

        verify(notifications).send(eq(matching), eq("Novo pedido perto de você"), anyString());
        for (UUID other : new UUID[] {otherSkill, otherDay, tooFar, rejected, client}) {
            verify(notifications, never()).send(eq(other), any(), any());
        }
    }

    @Test
    void mine_returnsOnlyMyJobs() throws Exception {
        String token = activeUserToken(TestData.email());
        String id = createdId(token, new JobData());
        createJob(activeUserToken(TestData.email()), new JobData()).andExpect(status().isCreated());

        getAs(token, "/api/jobs/mine")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", contains(id)));
    }

    @Test
    void nearby_returnsOnlyMatchingCategoryWithinRadius_sortedByDistance() throws Exception {
        String client = activeUserToken(TestData.email());
        String far = createdId(client, jobAt(8, "pintura"));
        String near = createdId(client, jobAt(2, "limpeza"));
        createdId(client, jobAt(1, "baba"));
        createdId(client, jobAt(12, "pintura"));

        getAs(workerToken("pintura\",\"limpeza", EVERY_DAY, 10), "/api/jobs/nearby")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].job.id", contains(near, far)))
                .andExpect(jsonPath("$[*].distanceKm", contains(2.0, 8.0)));
    }

    @Test
    void nearby_excludesJobsOnDaysProfessionalDoesNotWork() throws Exception {
        String client = activeUserToken(TestData.email());
        JobData sunday = new JobData();
        sunday.startsAt = next(DayOfWeek.SUNDAY, 8);
        createdId(client, sunday);
        // 23h on Saturday in Cuiabá is already Sunday in UTC.
        JobData saturdayNight = new JobData();
        saturdayNight.startsAt = next(DayOfWeek.SATURDAY, 23);
        String saturdayId = createdId(client, saturdayNight);

        getAs(workerToken("pintura", "\"SATURDAY\"", 10), "/api/jobs/nearby")
                .andExpect(jsonPath("$[*].job.id", contains(saturdayId)));
    }

    @Test
    void nearby_excludesOwnJobs() throws Exception {
        String token = workerToken("pintura", EVERY_DAY, 10);
        createdId(token, new JobData());

        getAs(token, "/api/jobs/nearby").andExpect(status().isOk()).andExpect(jsonPath("$", empty()));
    }

    @Test
    void nearby_excludesCanceledJobs() throws Exception {
        String client = activeUserToken(TestData.email());
        cancel(client, createdId(client, new JobData())).andExpect(status().isOk());

        getAs(workerToken("pintura", EVERY_DAY, 10), "/api/jobs/nearby").andExpect(jsonPath("$", empty()));
    }

    @Test
    void nearby_excludesJobsAlreadyStarted() throws Exception {
        String client = activeUserToken(TestData.email());
        String upcoming = createdId(client, new JobData());
        String started = createdId(client, new JobData());
        db.update("update jobs set starts_at = now() - interval '1 minute' where id = ?", UUID.fromString(started));

        getAs(workerToken("pintura", EVERY_DAY, 10), "/api/jobs/nearby")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].job.id", contains(upcoming)));
        getAs(client, "/api/jobs/" + started).andExpect(jsonPath("$.status").value("OPEN"));
    }

    @Test
    void nearby_showsNeighborhoodNotFullAddress() throws Exception {
        createdId(activeUserToken(TestData.email()), new JobData());

        getAs(workerToken("pintura", EVERY_DAY, 10), "/api/jobs/nearby")
                .andExpect(jsonPath("$[0].job.neighborhood").value("Popular"))
                .andExpect(jsonPath("$[0].job.keys()", hasSize(9)))
                .andExpect(content().string(not(containsString("Rui Barbosa"))));
    }

    @Test
    void nearby_withoutProfileOrInactive_returns403() throws Exception {
        String email = TestData.email();
        insertUser(email, UserStatus.REJECTED, false);
        String rejected = login(email);
        putProfile(rejected, "pintura", EVERY_DAY, 10);

        getAs(activeUserToken(TestData.email()), "/api/jobs/nearby").andExpect(status().isForbidden());
        getAs(rejected, "/api/jobs/nearby").andExpect(status().isForbidden());
    }

    @Test
    void detail_openJob_professionalSeesItWithoutAddressOrPhone() throws Exception {
        String id = createdId(activeUserToken(TestData.email()), new JobData());

        getAs(workerToken("limpeza", EVERY_DAY, 10), "/api/jobs/" + id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myRole").value("VIEWER"))
                .andExpect(jsonPath("$.addressText").value(nullValue()))
                .andExpect(jsonPath("$.counterpartPhone").value(nullValue()))
                .andExpect(content().string(not(containsString("Rui Barbosa"))));
        getAs(activeUserToken(TestData.email()), "/api/jobs/" + id).andExpect(status().isForbidden());
    }

    @Test
    void detail_hiredJob_onlyTheTwoSidesSeeItWithAddressAndPhone() throws Exception {
        String client = activeUserToken(TestData.email());
        String id = createdId(client, new JobData());
        String hiredEmail = TestData.email();
        UUID hired = insertUser(hiredEmail, UserStatus.APPROVED, false);
        db.update("update users set phone = '65911112222' where id = ?", hired);
        db.update("update jobs set status = 'HIRED', hired_professional_id = ? where id = ?",
                hired, UUID.fromString(id));

        getAs(login(hiredEmail), "/api/jobs/" + id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myRole").value("PROFESSIONAL"))
                .andExpect(jsonPath("$.addressText").value("Rua Rui Barbosa, 210"))
                .andExpect(jsonPath("$.counterpartPhone").value("65999887766"));
        getAs(client, "/api/jobs/" + id)
                .andExpect(jsonPath("$.hiredProfessional.id").value(hired.toString()))
                .andExpect(jsonPath("$.counterpartPhone").value("65911112222"));
        getAs(workerToken("pintura", EVERY_DAY, 10), "/api/jobs/" + id).andExpect(status().isForbidden());
    }

    @Test
    void detail_beforeHiring_showsApproximateLocation() throws Exception {
        lat = -15.61874;
        lng = -56.09521;
        String id = createdId(activeUserToken(TestData.email()), new JobData());
        String applicant = workerToken("pintura", EVERY_DAY, 10);

        expectLocation(applicant, id, -15.62, -56.1, true);
        applyTo(id, applicant);
        expectLocation(applicant, id, -15.62, -56.1, true);
    }

    @Test
    void detail_forClientAndHiredProfessional_showsExactLocation() throws Exception {
        String client = activeUserToken(TestData.email());
        String professional = professionalToken();
        String id = hiredJob(client, professional);
        db.update("update jobs set lat = -15.61874, lng = -56.09521 where id = ?", UUID.fromString(id));

        expectLocation(client, id, -15.61874, -56.09521, false);
        expectLocation(professional, id, -15.61874, -56.09521, false);
    }

    @Test
    void detail_unknownJob_returns404() throws Exception {
        getAs(activeUserToken(TestData.email()), "/api/jobs/" + UUID.randomUUID()).andExpect(status().isNotFound());
    }

    @Test
    void cancel_openJob_byOwner_becomesCanceled() throws Exception {
        String token = activeUserToken(TestData.email());
        String id = createdId(token, new JobData());

        cancel(token, id)
                .andExpect(status().isOk())
                .andExpect(content().json("{\"refundPercent\":0,\"refunded\":0.00,\"retained\":0.00}"));

        getAs(token, "/api/jobs/" + id).andExpect(jsonPath("$.status").value("CANCELED"));
        assertCanceledAtIsSet(id);
        cancel(token, id).andExpect(status().isConflict());
    }

    @Test
    void cancel_byOtherUser_returns403() throws Exception {
        String owner = activeUserToken(TestData.email());
        String id = createdId(owner, new JobData());

        cancel(activeUserToken(TestData.email()), id).andExpect(status().isForbidden());

        getAs(owner, "/api/jobs/" + id).andExpect(jsonPath("$.status").value("OPEN"));
    }

    private void expectLocation(String token, String id, double lat, double lng, boolean approximate)
            throws Exception {
        getAs(token, "/api/jobs/" + id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lat").value(lat))
                .andExpect(jsonPath("$.lng").value(lng))
                .andExpect(jsonPath("$.locationApproximate").value(approximate));
    }

    private void assertCanceledAtIsSet(String id) {
        assertNotNull(db.queryForObject(
                "select canceled_at from jobs where id = ?", Timestamp.class, UUID.fromString(id)));
    }

    /** The request of a valid job at this test's place; tests change only what matters to them. */
    private class JobData {
        String category = "pintura";
        String price = "220";
        double lat = JobIT.this.lat;
        Instant startsAt = Instant.now().plus(2, ChronoUnit.DAYS);
        Instant deadlineAt;

        String json() {
            Instant deadline = deadlineAt == null ? startsAt.plus(5, ChronoUnit.HOURS) : deadlineAt;

            return """
                    {"categorySlug":"%s","title":"Pintura do muro da frente","description":"Muro de 12 metros",
                     "tasks":["Lixar","Pintar duas demãos"],"startsAt":"%s","deadlineAt":"%s",
                     "addressText":"Rua Rui Barbosa, 210","neighborhood":"Popular",
                     "lat":%s,"lng":%s,"price":%s}
                    """.formatted(category, iso(startsAt), iso(deadline), lat, lng, price);
        }
    }

    private static String iso(Instant instant) {
        return DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(instant.atZone(CUIABA));
    }

    private JobData jobAt(double km, String category) {
        JobData job = new JobData();
        job.lat = lat + km * KM;
        job.category = category;

        return job;
    }

    private static Instant next(DayOfWeek day, int hour) {
        return LocalDate.now(CUIABA).with(TemporalAdjusters.next(day))
                .atTime(LocalTime.of(hour, 0)).atZone(CUIABA).toInstant();
    }

    private UUID worker(UserStatus status, String skill, String days, int radiusKm) throws Exception {
        String email = TestData.email();
        UUID id = insertUser(email, status, false);
        putProfile(login(email), skill, days, radiusKm);

        return id;
    }

    private String workerToken(String skill, String days, int radiusKm) throws Exception {
        String token = activeUserToken(TestData.email());
        putProfile(token, skill, days, radiusKm);

        return token;
    }

    private void putProfile(String token, String skill, String days, int radiusKm) throws Exception {
        mvc.perform(put("/api/me/professional-profile").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"skills":["%s"],"radiusKm":%d,"lat":%s,"lng":%s,"availableDays":[%s],"bio":null}
                                """.formatted(skill, radiusKm, lat, lng, days)))
                .andExpect(status().isOk());
    }

    private ResultActions createJob(String token, JobData job) throws Exception {
        return postAs(token, "/api/jobs", job.json());
    }

    private String createdId(String token, JobData job) throws Exception {
        String body = createJob(token, job).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        return JsonPath.read(body, "$.id");
    }

    private ResultActions cancel(String token, String id) throws Exception {
        return postAs(token, "/api/jobs/" + id + "/cancel", "");
    }
}

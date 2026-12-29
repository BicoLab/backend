package br.com.bicoja.checkin;

import br.com.bicoja.AdjustableClock;
import br.com.bicoja.IntegrationTest;
import br.com.bicoja.TestData;
import br.com.bicoja.notifications.NotificationSender;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

import java.time.Duration;
import java.time.Instant;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CheckinIT extends IntegrationTest {

    @TestConfiguration
    static class TestTime {

        @Bean
        @Primary
        AdjustableClock adjustableClock() {
            return new AdjustableClock();
        }
    }

    private static final double JOB_LAT = -15.62;
    private static final double METERS_PER_DEGREE = 111_195;

    @MockitoBean
    NotificationSender notifications;

    @Autowired
    AdjustableClock clock;

    @Autowired
    CheckinService checkinService;

    private String client;
    private String professional;
    private String jobId;
    private Instant startsAt;
    private Instant deadlineAt;

    @BeforeEach
    void hiredJobAboutToStart() throws Exception {
        client = activeUserToken(TestData.email());
        professional = professionalToken();
        jobId = hiredJob(client, professional);
        String job = getAs(client, "/api/jobs/" + jobId).andReturn().getResponse().getContentAsString();
        startsAt = Instant.parse(JsonPath.read(job, "$.startsAt"));
        deadlineAt = Instant.parse(JsonPath.read(job, "$.deadlineAt"));
        clock.moveTo(startsAt.minus(Duration.ofMinutes(30)));
    }

    /** The database is shared, so a clock left in the future would let the scheduler expire other tests' charges. */
    @AfterEach
    void backToRealTime() {
        clock.reset();
    }

    @Test
    void checkin_within100m_jobInProgress() throws Exception {
        checkinAt(professional, 50, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.method").value("GPS"))
                .andExpect(jsonPath("$.distanceMeters").value(50))
                .andExpect(jsonPath("$.photoStatus").value(nullValue()))
                .andExpect(jsonPath("$.at").isNotEmpty());

        expectJob("IN_PROGRESS");
        getAs(client, "/api/jobs/" + jobId)
                .andExpect(jsonPath("$.checkin.method").value("GPS"))
                .andExpect(jsonPath("$.checkin.distanceMeters").value(50))
                .andExpect(jsonPath("$.checkin.photoKey").value(nullValue()));
    }

    @Test
    void checkin_twice_returns409() throws Exception {
        checkinAt(professional, 50, null).andExpect(status().isOk());

        checkinAt(professional, 50, null).andExpect(status().isConflict());
    }

    @Test
    void checkin_twoHoursBeforeStart_returns422() throws Exception {
        clock.moveTo(startsAt.minus(Duration.ofHours(2)));

        checkinAt(professional, 50, null)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("O registro de chegada abre 1 hora antes do início"));
        expectJob("HIRED");
    }

    @Test
    void checkin_afterDeadline_returns422() throws Exception {
        clock.moveTo(deadlineAt.plusSeconds(60));

        checkinAt(professional, 50, null)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("O prazo deste serviço já terminou"));
        expectJob("HIRED");
    }

    @Test
    void checkin_at200mWithoutPhoto_returns422() throws Exception {
        checkinAt(professional, 200, null)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("Tire uma foto do local para registrar a chegada"));
        expectJob("HIRED");
    }

    @Test
    void checkin_at400mEvenWithPhoto_returns422() throws Exception {
        checkinAt(professional, 400, TestData.jpeg())
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("Você está a mais de 300 m do local do serviço"));
        expectJob("HIRED");
    }

    @Test
    void checkin_at200mWithPhoto_clientRejects_thenSendsAgain_clientAccepts() throws Exception {
        checkinAt(professional, 200, TestData.jpeg())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.method").value("PHOTO"))
                .andExpect(jsonPath("$.distanceMeters").value(200))
                .andExpect(jsonPath("$.photoStatus").value("PENDING"));
        expectJob("HIRED");
        verify(notifications).send(eq(idOf(client)), eq("Confira a foto de chegada"), any());

        review(client, "reject").andExpect(status().isNoContent());
        expectJob("HIRED");
        expectPhoto("REJECTED");
        verify(notifications).send(eq(idOf(professional)), eq("Foto de chegada recusada"), any());

        clock.advance(Duration.ofMinutes(1));
        checkinAt(professional, 200, TestData.png()).andExpect(status().isOk());
        expectPhoto("PENDING");
        review(client, "accept").andExpect(status().isNoContent());
        expectJob("IN_PROGRESS");
        expectPhoto("ACCEPTED");
    }

    @Test
    void checkin_withoutGps_photoGoesToTheClient() throws Exception {
        send(professional, multipart(checkinPath()).file(photo(TestData.jpeg())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.method").value("PHOTO"))
                .andExpect(jsonPath("$.distanceMeters").value(nullValue()))
                .andExpect(jsonPath("$.photoStatus").value("PENDING"));
    }

    @Test
    void checkin_whilePhotoPending_returns409() throws Exception {
        checkinAt(professional, 200, TestData.jpeg()).andExpect(status().isOk());

        checkinAt(professional, 200, TestData.jpeg()).andExpect(status().isConflict());
    }

    @Test
    void checkin_impossibleLocation_returns400() throws Exception {
        send(professional, multipart(checkinPath()).param("lat", "NaN").param("lng", "-56.1").param("accuracy", "10"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void photo_notReviewedFor15Min_autoAccepted() throws Exception {
        checkinAt(professional, 200, TestData.jpeg()).andExpect(status().isOk());

        clock.advance(Duration.ofMinutes(14));
        checkinService.autoAcceptExpiredPhotos();
        expectJob("HIRED");
        expectPhoto("PENDING");

        clock.advance(Duration.ofMinutes(1));
        review(client, "reject").andExpect(status().isConflict());
        checkinService.autoAcceptExpiredPhotos();
        expectJob("IN_PROGRESS");
        expectPhoto("ACCEPTED");
    }

    @Test
    void photo_ofCanceledJob_isNotAutoAccepted() throws Exception {
        checkinAt(professional, 200, TestData.jpeg()).andExpect(status().isOk());
        db.update("update jobs set status = 'CANCELED' where id = ?::uuid", jobId);

        clock.advance(Duration.ofMinutes(20));
        checkinService.autoAcceptExpiredPhotos();

        expectJob("CANCELED");
    }

    @Test
    void checkin_byNonHiredProfessional_returns403() throws Exception {
        checkinAt(professionalToken(), 50, null).andExpect(status().isForbidden());
        checkinAt(client, 50, null).andExpect(status().isForbidden());
        expectJob("HIRED");
    }

    @Test
    void review_byAnyoneButTheClient_returns403() throws Exception {
        checkinAt(professional, 200, TestData.jpeg()).andExpect(status().isOk());

        review(professional, "accept").andExpect(status().isForbidden());
        review(professionalToken(), "accept").andExpect(status().isForbidden());
        expectJob("HIRED");
    }

    @Test
    void review_withoutPhoto_returns409() throws Exception {
        review(client, "accept").andExpect(status().isConflict());
    }

    @Test
    void photo_isVisibleOnlyToTheTwoSidesAndAdmins() throws Exception {
        byte[] photo = TestData.jpeg();
        checkinAt(professional, 200, photo).andExpect(status().isOk());
        String job = getAs(client, "/api/jobs/" + jobId).andReturn().getResponse().getContentAsString();
        String path = "/api/files/" + JsonPath.<String>read(job, "$.checkin.photoKey");

        getAs(client, path).andExpect(status().isOk()).andExpect(content().bytes(photo));
        getAs(professional, path).andExpect(status().isOk());
        getAs(adminToken(), path).andExpect(status().isOk());
        getAs(professionalToken(), path).andExpect(status().isForbidden());
    }

    /** Checks in this many meters north of the job, with a precise GPS. */
    private ResultActions checkinAt(String token, double meters, byte[] photo) throws Exception {
        MockMultipartHttpServletRequestBuilder request = multipart(checkinPath());
        if (photo != null) {
            request.file(photo(photo));
        }
        request.param("lat", String.valueOf(JOB_LAT + meters / METERS_PER_DEGREE))
                .param("lng", "-56.1")
                .param("accuracy", "10");

        return send(token, request);
    }

    private ResultActions send(String token, MockMultipartHttpServletRequestBuilder request) throws Exception {
        request.header("Authorization", bearer(token));

        return mvc.perform(request);
    }

    private ResultActions review(String token, String answer) throws Exception {
        return postAs(token, "/api/jobs/" + jobId + "/checkin-photo/" + answer, "");
    }

    private void expectJob(String status) throws Exception {
        getAs(client, "/api/jobs/" + jobId).andExpect(jsonPath("$.status").value(status));
    }

    private void expectPhoto(String status) throws Exception {
        getAs(client, "/api/jobs/" + jobId).andExpect(jsonPath("$.checkin.photoStatus").value(status));
    }

    private String checkinPath() {
        return "/api/jobs/" + jobId + "/checkin";
    }

    private static MockMultipartFile photo(byte[] bytes) {
        return new MockMultipartFile("photo", "foto.jpg", "image/jpeg", bytes);
    }
}

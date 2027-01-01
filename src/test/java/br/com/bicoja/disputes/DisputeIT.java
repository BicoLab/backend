package br.com.bicoja.disputes;

import br.com.bicoja.AdjustableClock;
import br.com.bicoja.IntegrationTest;
import br.com.bicoja.TestData;
import br.com.bicoja.TestTime;
import br.com.bicoja.jobs.JobCompletionService;
import br.com.bicoja.notifications.NotificationSender;
import com.jayway.jsonpath.JsonPath;
import org.hamcrest.Matcher;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(TestTime.class)
class DisputeIT extends IntegrationTest {

    private static final String TOO_LATE = "O prazo para contestar terminou";

    @MockitoBean
    NotificationSender notifications;

    @Autowired
    AdjustableClock clock;

    @Autowired
    JobCompletionService completionService;

    private String client;
    private String professional;
    private String jobId;

    @BeforeEach
    void finishedJob() throws Exception {
        client = activeUserToken(TestData.email());
        professional = professionalToken();
        jobId = hiredJob(client, professional, "200.00");
        String job = getAs(client, "/api/jobs/" + jobId).andReturn().getResponse().getContentAsString();
        clock.moveTo(Instant.parse(JsonPath.read(job, "$.startsAt")));
        mvc.perform(multipart("/api/jobs/" + jobId + "/checkin").param("lat", "-15.62").param("lng", "-56.1")
                        .param("accuracy", "10").header("Authorization", bearer(professional)))
                .andExpect(status().isOk());
        postAs(professional, "/api/jobs/" + jobId + "/finish", "").andExpect(status().isNoContent());
    }

    @AfterEach
    void backToRealTime() {
        clock.reset();
    }

    @Test
    void dispute_within24h_jobDisputed_paymentStillHeld() throws Exception {
        clock.advance(Duration.ofHours(24).minusMinutes(1));

        dispute(client).andExpect(status().isCreated());

        expectJob("DISPUTED");
        expectPayment("HELD");
        expectNothingInWallet();
        verify(notifications).send(eq(idOf(professional)), eq("O contratante contestou a conclusão"), any());
    }

    @Test
    void dispute_isShownToBothSides() throws Exception {
        getAs(client, "/api/jobs/" + jobId).andExpect(jsonPath("$.dispute").value(nullValue()));

        openDispute();

        for (String token : new String[] {client, professional}) {
            getAs(token, "/api/jobs/" + jobId)
                    .andExpect(jsonPath("$.dispute.id").isNotEmpty())
                    .andExpect(jsonPath("$.dispute.reason").value("INCOMPLETE"))
                    .andExpect(jsonPath("$.dispute.description").value("Faltou pintar um lado"))
                    .andExpect(jsonPath("$.dispute.professionalResponse").value(nullValue()))
                    .andExpect(jsonPath("$.dispute.status").value("OPEN"))
                    .andExpect(jsonPath("$.dispute.decision").value(nullValue()));
        }
    }

    @Test
    void dispute_after24h_returns409() throws Exception {
        clock.advance(Duration.ofHours(24));

        dispute(client).andExpect(status().isConflict()).andExpect(jsonPath("$.message").value(TOO_LATE));
        expectJob("AWAITING_CONFIRMATION");

        completionService.autoConfirmExpired();
        dispute(client).andExpect(status().isConflict()).andExpect(jsonPath("$.message").value(TOO_LATE));
        expectJob("COMPLETED");
    }

    @Test
    void dispute_beforeFinish_orAfterConfirm_returns409() throws Exception {
        postAs(client, "/api/jobs/" + jobId + "/confirm", "").andExpect(status().isNoContent());
        dispute(client).andExpect(status().isConflict());
        expectJob("COMPLETED");

        jobId = hiredJob(client, professional);
        dispute(client).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Este serviço não está aguardando confirmação"));
        expectJob("HIRED");
    }

    @Test
    void dispute_twice_returns409() throws Exception {
        openDispute();

        dispute(client).andExpect(status().isConflict());
    }

    @Test
    void dispute_byProfessional_returns403() throws Exception {
        for (String token : new String[] {professional, activeUserToken(TestData.email())}) {
            dispute(token).andExpect(status().isForbidden());
        }

        expectJob("AWAITING_CONFIRMATION");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"reason\":\"DAMAGE\"}",
            "{\"reason\":\"DAMAGE\",\"description\":\"  \"}"
    })
    void dispute_withoutDescription_returns400(String body) throws Exception {
        postAs(client, "/api/jobs/" + jobId + "/dispute", body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.description")
                        .value("Escreva o que aconteceu para a equipe analisar."));

        expectJob("AWAITING_CONFIRMATION");
    }

    @Test
    void dispute_withoutValidReason_returns400() throws Exception {
        for (String body : new String[] {"{\"description\":\"Algo\"}", "{\"reason\":\"X\",\"description\":\"Algo\"}"}) {
            postAs(client, "/api/jobs/" + jobId + "/dispute", body).andExpect(status().isBadRequest());
        }

        expectJob("AWAITING_CONFIRMATION");
    }

    @Test
    void disputedJob_notAutoConfirmed() throws Exception {
        openDispute();

        clock.advance(Duration.ofHours(48));
        completionService.autoConfirmExpired();
        postAs(client, "/api/jobs/" + jobId + "/confirm", "").andExpect(status().isConflict());

        expectJob("DISPUTED");
        expectPayment("HELD");
        expectNothingInWallet();
    }

    @Test
    void professional_respondsOnce() throws Exception {
        openDispute();

        respond(professional, "Pintei o muro todo").andExpect(status().isNoContent());
        respond(professional, "Outra resposta").andExpect(status().isConflict());

        getAs(client, "/api/jobs/" + jobId)
                .andExpect(jsonPath("$.dispute.professionalResponse").value("Pintei o muro todo"));
    }

    @Test
    void respond_byAnyoneButTheProfessional_returns403() throws Exception {
        openDispute();

        respond(client, "Resposta").andExpect(status().isForbidden());
        respond(professionalToken(), "Resposta").andExpect(status().isForbidden());

        getAs(client, "/api/jobs/" + jobId)
                .andExpect(jsonPath("$.dispute.professionalResponse").value(nullValue()));
    }

    @Test
    void respond_blank_returns400() throws Exception {
        openDispute();

        respond(professional, " ").andExpect(status().isBadRequest());
    }

    @Test
    void respond_withoutDisputeOrAfterDecision_returns409() throws Exception {
        respond(professional, "Resposta").andExpect(status().isConflict());

        decide(adminToken(), openDispute(), "REFUND").andExpect(status().isNoContent());

        respond(professional, "Resposta").andExpect(status().isConflict());
    }

    @Test
    void adminDecidesRelease_creditsProfessional() throws Exception {
        String disputeId = openDispute();
        clock.advance(Duration.ofHours(48));

        decide(adminToken(), disputeId, "RELEASE").andExpect(status().isNoContent());

        expectJob("COMPLETED");
        expectPayment("RELEASED");
        getAs(professional, "/api/wallet")
                .andExpect(jsonPath("$.balance").value(190.0))
                .andExpect(jsonPath("$.entries", hasSize(1)))
                .andExpect(jsonPath("$.entries[0].type").value("JOB_PAYMENT"));
        expectDecision("RELEASE");
        verify(notifications).send(eq(idOf(client)), eq("Contestação decidida: pagamento liberado ao profissional"),
                any());
        verify(notifications).send(eq(idOf(professional)), eq("Pagamento liberado"), any());
    }

    @Test
    void adminDecidesRefund_refundsClient_jobCanceled() throws Exception {
        decide(adminToken(), openDispute(), "REFUND").andExpect(status().isNoContent());

        expectJob("CANCELED");
        expectPayment("REFUNDED");
        assertEquals(new BigDecimal("200.00"), db.queryForObject(
                "select refunded_amount from payments where job_id = ?", BigDecimal.class, UUID.fromString(jobId)));
        expectNothingInWallet();
        expectDecision("REFUND");
        for (String token : new String[] {client, professional}) {
            verify(notifications).send(eq(idOf(token)),
                    eq("Contestação decidida: pagamento devolvido ao contratante"), any());
        }
    }

    @Test
    void decide_recordsWhoDecidedAndTheNote() throws Exception {
        String admin = adminToken();
        String disputeId = openDispute();

        decide(admin, disputeId, "RELEASE").andExpect(status().isNoContent());

        assertEquals(1, db.queryForObject("""
                select count(*) from disputes
                where id = ?::uuid and resolved_by = ? and decision_note = 'Fotos conferidas' and resolved_at is not null
                """, Integer.class, disputeId, idOf(admin)));
    }

    @Test
    void decide_withoutNote_isAllowed() throws Exception {
        postAs(adminToken(), "/api/admin/disputes/" + openDispute() + "/decide", "{\"decision\":\"RELEASE\"}")
                .andExpect(status().isNoContent());
    }

    @Test
    void decide_twice_returns409_andCreditsOnce() throws Exception {
        String admin = adminToken();
        String disputeId = openDispute();
        decide(admin, disputeId, "RELEASE").andExpect(status().isNoContent());

        decide(admin, disputeId, "REFUND").andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Esta contestação já foi decidida"));

        expectJob("COMPLETED");
        expectPayment("RELEASED");
    }

    @Test
    void decide_withoutDecision_returns400_andUnknownDispute_returns404() throws Exception {
        String admin = adminToken();

        postAs(admin, "/api/admin/disputes/" + openDispute() + "/decide", "{\"note\":\"Algo\"}")
                .andExpect(status().isBadRequest());
        decide(admin, UUID.randomUUID().toString(), "RELEASE").andExpect(status().isNotFound());

        expectJob("DISPUTED");
    }

    @Test
    void adminEndpoints_byOtherUsers_return403() throws Exception {
        String disputeId = openDispute();

        decide(client, disputeId, "REFUND").andExpect(status().isForbidden());
        getAs(client, "/api/admin/disputes").andExpect(status().isForbidden());

        expectJob("DISPUTED");
    }

    @Test
    void adminList_showsTheDispute_andFiltersByStatus() throws Exception {
        String admin = adminToken();
        String disputeId = openDispute();
        respond(professional, "Pintei o muro todo").andExpect(status().isNoContent());
        String found = "$.content[?(@.id == '" + disputeId + "')]";

        getAs(admin, "/api/admin/disputes?status=OPEN&size=100")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath(found + ".code").value(matchesCode()))
                .andExpect(jsonPath(found + ".jobId").value(jobId))
                .andExpect(jsonPath("$.content[0].jobCode").value(startsWith("S-")))
                .andExpect(jsonPath(found + ".jobTitle").value("Pintura do muro da frente"))
                .andExpect(jsonPath(found + ".reason").value("INCOMPLETE"))
                .andExpect(jsonPath(found + ".description").value("Faltou pintar um lado"))
                .andExpect(jsonPath(found + ".professionalResponse").value("Pintei o muro todo"))
                .andExpect(jsonPath(found + ".status").value("OPEN"))
                .andExpect(jsonPath(found + ".createdAt", not(empty())));
        getAs(admin, "/api/admin/disputes?status=RESOLVED&size=100").andExpect(jsonPath(found, empty()));

        decide(admin, disputeId, "RELEASE").andExpect(status().isNoContent());

        getAs(admin, "/api/admin/disputes?status=OPEN&size=100").andExpect(jsonPath(found, empty()));
        getAs(admin, "/api/admin/disputes?size=100").andExpect(jsonPath(found + ".decision").value("RELEASE"));
    }

    private static Matcher<Iterable<? super String>> matchesCode() {
        return hasItem(matchesPattern("C-\\d{3,}"));
    }

    private ResultActions dispute(String token) throws Exception {
        return postAs(token, "/api/jobs/" + jobId + "/dispute",
                "{\"reason\":\"INCOMPLETE\",\"description\":\" Faltou pintar um lado \"}");
    }

    /** Disputes the job as the client and returns the id of the dispute. */
    private String openDispute() throws Exception {
        dispute(client).andExpect(status().isCreated());
        String job = getAs(client, "/api/jobs/" + jobId).andReturn().getResponse().getContentAsString();

        return JsonPath.read(job, "$.dispute.id");
    }

    private ResultActions respond(String token, String text) throws Exception {
        return postAs(token, "/api/jobs/" + jobId + "/dispute/response", "{\"text\":\"%s\"}".formatted(text));
    }

    private ResultActions decide(String token, String disputeId, String decision) throws Exception {
        return postAs(token, "/api/admin/disputes/" + disputeId + "/decide",
                "{\"decision\":\"%s\",\"note\":\"Fotos conferidas\"}".formatted(decision));
    }

    private void expectJob(String status) throws Exception {
        getAs(client, "/api/jobs/" + jobId).andExpect(jsonPath("$.status").value(status));
    }

    private void expectPayment(String status) throws Exception {
        getAs(client, "/api/jobs/" + jobId).andExpect(jsonPath("$.payment.status").value(status));
    }

    private void expectDecision(String decision) throws Exception {
        getAs(client, "/api/jobs/" + jobId)
                .andExpect(jsonPath("$.dispute.status").value("RESOLVED"))
                .andExpect(jsonPath("$.dispute.decision").value(decision));
    }

    private void expectNothingInWallet() throws Exception {
        getAs(professional, "/api/wallet").andExpect(jsonPath("$.entries", empty()));
    }
}

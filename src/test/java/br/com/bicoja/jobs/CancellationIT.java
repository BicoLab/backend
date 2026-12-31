package br.com.bicoja.jobs;

import br.com.bicoja.AdjustableClock;
import br.com.bicoja.IntegrationTest;
import br.com.bicoja.TestData;
import br.com.bicoja.TestTime;
import br.com.bicoja.notifications.NotificationSender;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(TestTime.class)
class CancellationIT extends IntegrationTest {

    private static final String NOTICE = "Serviço cancelado pelo contratante";

    @MockitoBean
    NotificationSender notifications;

    @Autowired
    AdjustableClock clock;

    private String client;
    private String professional;
    private String jobId;
    private Instant startsAt;

    @BeforeEach
    void hireForTheJob() throws Exception {
        client = activeUserToken(TestData.email());
        professional = professionalToken();
        useJob(hiredJob(client, professional, "200.00"));
    }

    @AfterEach
    void backToRealTime() {
        clock.reset();
    }

    @Test
    void cancel_hired7hBefore_refundsAll() throws Exception {
        clock.moveTo(startsAt.minus(Duration.ofHours(7)));

        cancel(client).andExpect(status().isOk()).andExpect(result(100, "200.00", "0.00"));

        expectJob("CANCELED");
        expectPayment("REFUNDED", "200.00");
        expectNothingInWallet();
        verify(notifications).send(eq(idOf(professional)), eq(NOTICE), any());
    }

    @Test
    void cancel_hired4hBefore_refunds90() throws Exception {
        clock.moveTo(startsAt.minus(Duration.ofHours(4)));

        cancel(client).andExpect(status().isOk()).andExpect(result(90, "180.00", "20.00"));

        expectPayment("PARTIALLY_REFUNDED", "180.00");
        expectRetained("19.00");
    }

    @Test
    void cancel_hired1hBefore_refunds80_andCreditsRetainedToProfessional() throws Exception {
        clock.moveTo(startsAt.minus(Duration.ofHours(1)));

        cancel(client).andExpect(status().isOk()).andExpect(result(80, "160.00", "40.00"));

        expectJob("CANCELED");
        expectPayment("PARTIALLY_REFUNDED", "160.00");
        expectRetained("38.00");
    }

    @Test
    void cancel_afterCheckin_refunds50() throws Exception {
        checkIn();

        cancel(client).andExpect(status().isOk()).andExpect(result(50, "100.00", "100.00"));

        expectJob("CANCELED");
        expectPayment("PARTIALLY_REFUNDED", "100.00");
        expectRetained("95.00");
    }

    @Test
    void cancel_priceWithCents_roundsHalfUp() throws Exception {
        useJob(hiredJob(client, professional, "99.95"));
        clock.moveTo(startsAt.minus(Duration.ofHours(4)));

        // 90% is 89.955; the 9.99 left pays a commission of 0.4995.
        cancel(client).andExpect(status().isOk()).andExpect(result(90, "89.96", "9.99"));

        expectRetained("9.49");
    }

    @Test
    void cancel_whenRetainedRoundsToZero_creditsNothing() throws Exception {
        useJob(hiredJob(client, professional, "0.01"));
        clock.moveTo(startsAt.minus(Duration.ofHours(1)));

        cancel(client).andExpect(status().isOk()).andExpect(result(80, "0.01", "0.00"));

        expectPayment("REFUNDED", "0.01");
        expectNothingInWallet();
    }

    @Test
    void cancel_twice_returns409_andRefundsOnce() throws Exception {
        clock.moveTo(startsAt.minus(Duration.ofHours(1)));
        cancel(client).andExpect(status().isOk());

        cancel(client).andExpect(status().isConflict());

        expectRetained("38.00");
    }

    @Test
    void cancel_awaitingConfirmation_returns409() throws Exception {
        checkIn();
        postAs(professional, "/api/jobs/" + jobId + "/finish", "").andExpect(status().isNoContent());

        for (ResultActions refused : new ResultActions[] {preview(client), cancel(client)}) {
            refused.andExpect(status().isConflict())
                    .andExpect(jsonPath("$.message").value("Este pedido não pode mais ser cancelado"));
        }

        expectJob("AWAITING_CONFIRMATION");
        expectPayment("HELD", "0.00");
        expectNothingInWallet();
    }

    @Test
    void cancel_byProfessional_returns403() throws Exception {
        for (String token : new String[] {professional, activeUserToken(TestData.email())}) {
            cancel(token).andExpect(status().isForbidden());
            preview(token).andExpect(status().isForbidden());
        }

        expectJob("HIRED");
        expectPayment("HELD", "0.00");
    }

    @Test
    void cancelPreview_matchesCancel() throws Exception {
        clock.moveTo(startsAt.minus(Duration.ofHours(1)));

        String preview = preview(client).andExpect(status().isOk()).andExpect(result(80, "160.00", "40.00"))
                .andReturn().getResponse().getContentAsString();
        expectJob("HIRED");
        expectPayment("HELD", "0.00");
        expectNothingInWallet();
        verify(notifications, never()).send(any(), eq(NOTICE), any());

        cancel(client).andExpect(status().isOk()).andExpect(content().string(preview));
    }

    @Test
    void cancelPreview_openJob_hasNothingToRefund() throws Exception {
        useJob(openJob(client));

        preview(client).andExpect(status().isOk()).andExpect(result(0, "0.00", "0.00"));

        expectJob("OPEN");
    }

    private void useJob(String id) throws Exception {
        jobId = id;
        String job = getAs(client, "/api/jobs/" + id).andReturn().getResponse().getContentAsString();
        startsAt = Instant.parse(JsonPath.read(job, "$.startsAt"));
    }

    private void checkIn() throws Exception {
        clock.moveTo(startsAt);
        mvc.perform(multipart("/api/jobs/" + jobId + "/checkin").param("lat", "-15.62").param("lng", "-56.1")
                        .param("accuracy", "10").header("Authorization", bearer(professional)))
                .andExpect(status().isOk());
    }

    private ResultActions cancel(String token) throws Exception {
        return postAs(token, "/api/jobs/" + jobId + "/cancel", "");
    }

    private ResultActions preview(String token) throws Exception {
        return getAs(token, "/api/jobs/" + jobId + "/cancel-preview");
    }

    private static ResultMatcher result(int percent, String refunded, String retained) {
        return content().string("{\"refundPercent\":%d,\"refunded\":%s,\"retained\":%s}"
                .formatted(percent, refunded, retained));
    }

    private void expectJob(String status) throws Exception {
        getAs(client, "/api/jobs/" + jobId).andExpect(jsonPath("$.status").value(status));
    }

    private void expectPayment(String status, String refunded) throws Exception {
        getAs(client, "/api/jobs/" + jobId).andExpect(jsonPath("$.payment.status").value(status));
        assertEquals(new BigDecimal(refunded), db.queryForObject(
                "select refunded_amount from payments where job_id = ?", BigDecimal.class, UUID.fromString(jobId)));
    }

    /** The professional's only entry is what the late cancellation left, without the commission. */
    private void expectRetained(String amount) throws Exception {
        getAs(professional, "/api/wallet")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(Double.parseDouble(amount)))
                .andExpect(jsonPath("$.entries", hasSize(1)))
                .andExpect(jsonPath("$.entries[0].type").value("CANCELLATION_RETAINED"))
                .andExpect(jsonPath("$.entries[0].jobId").value(jobId));
    }

    private void expectNothingInWallet() throws Exception {
        getAs(professional, "/api/wallet").andExpect(jsonPath("$.entries", empty()));
    }
}

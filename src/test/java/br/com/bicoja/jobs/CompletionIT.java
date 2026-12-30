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

import java.time.Duration;
import java.time.Instant;

import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(TestTime.class)
class CompletionIT extends IntegrationTest {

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
    void jobInProgress() throws Exception {
        client = activeUserToken(TestData.email());
        professional = professionalToken();
        jobId = hiredJob(client, professional, "200.00");
        String job = getAs(client, "/api/jobs/" + jobId).andReturn().getResponse().getContentAsString();
        clock.moveTo(Instant.parse(JsonPath.read(job, "$.startsAt")));
        mvc.perform(multipart("/api/jobs/" + jobId + "/checkin").param("lat", "-15.62").param("lng", "-56.1")
                        .param("accuracy", "10").header("Authorization", bearer(professional)))
                .andExpect(status().isOk());
    }

    @AfterEach
    void backToRealTime() {
        clock.reset();
    }

    @Test
    void finish_thenConfirm_creditsNetToWallet() throws Exception {
        finish(professional).andExpect(status().isNoContent());
        expectJob("AWAITING_CONFIRMATION");
        expectPayment("HELD");
        expectNothingInWallet();
        verify(notifications).send(eq(idOf(client)), eq("Confirme a conclusão do serviço"), any());

        confirm(client).andExpect(status().isNoContent());
        expectJob("COMPLETED");
        expectPayment("RELEASED");
        getAs(professional, "/api/wallet")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(190.0))
                .andExpect(jsonPath("$.entries", hasSize(1)))
                .andExpect(jsonPath("$.entries[0].type").value("JOB_PAYMENT"))
                .andExpect(jsonPath("$.entries[0].amount").value(190.0))
                .andExpect(jsonPath("$.entries[0].jobId").value(jobId))
                .andExpect(jsonPath("$.entries[0].status").value(nullValue()))
                .andExpect(jsonPath("$.entries[0].at").isNotEmpty());
        verify(notifications).send(eq(idOf(professional)), eq("Pagamento liberado"), any());
    }

    @Test
    void confirm_twice_returns409_andCreditsOnce() throws Exception {
        finish(professional).andExpect(status().isNoContent());
        confirm(client).andExpect(status().isNoContent());

        confirm(client).andExpect(status().isConflict());

        expectBalance(190.0);
    }

    @Test
    void finish_whenNotInProgress_returns409() throws Exception {
        jobId = hiredJob(client, professional);

        finish(professional).andExpect(status().isConflict());
        expectJob("HIRED");
    }

    @Test
    void finish_byAnyoneButTheProfessional_returns403() throws Exception {
        finish(client).andExpect(status().isForbidden());
        finish(professionalToken()).andExpect(status().isForbidden());
        expectJob("IN_PROGRESS");
    }

    @Test
    void confirm_beforeFinish_returns409() throws Exception {
        confirm(client).andExpect(status().isConflict());
        expectJob("IN_PROGRESS");
        expectNothingInWallet();
    }

    @Test
    void confirm_byProfessional_returns403() throws Exception {
        finish(professional).andExpect(status().isNoContent());

        confirm(professional).andExpect(status().isForbidden());
        confirm(activeUserToken(TestData.email())).andExpect(status().isForbidden());
        expectJob("AWAITING_CONFIRMATION");
        expectNothingInWallet();
    }

    @Test
    void notConfirmedFor24h_autoConfirmed() throws Exception {
        finish(professional).andExpect(status().isNoContent());

        clock.advance(Duration.ofHours(24).minusMinutes(1));
        completionService.autoConfirmExpired();
        expectJob("AWAITING_CONFIRMATION");

        clock.advance(Duration.ofMinutes(1));
        completionService.autoConfirmExpired();
        completionService.autoConfirmExpired();
        expectJob("COMPLETED");
        expectPayment("RELEASED");
        expectBalance(190.0);
    }

    @Test
    void disputedJob_isNeverAutoConfirmed() throws Exception {
        finish(professional).andExpect(status().isNoContent());
        db.update("update jobs set status = 'DISPUTED' where id = ?::uuid", jobId);

        clock.advance(Duration.ofHours(48));
        completionService.autoConfirmExpired();

        expectJob("DISPUTED");
        expectPayment("HELD");
        expectNothingInWallet();
    }

    private ResultActions finish(String token) throws Exception {
        return postAs(token, "/api/jobs/" + jobId + "/finish", "");
    }

    private ResultActions confirm(String token) throws Exception {
        return postAs(token, "/api/jobs/" + jobId + "/confirm", "");
    }

    private void expectJob(String status) throws Exception {
        getAs(client, "/api/jobs/" + jobId).andExpect(jsonPath("$.status").value(status));
    }

    private void expectPayment(String status) throws Exception {
        getAs(client, "/api/jobs/" + jobId).andExpect(jsonPath("$.payment.status").value(status));
    }

    private void expectBalance(double balance) throws Exception {
        getAs(professional, "/api/wallet").andExpect(jsonPath("$.balance").value(balance));
    }

    private void expectNothingInWallet() throws Exception {
        getAs(professional, "/api/wallet")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(0.0))
                .andExpect(jsonPath("$.entries", empty()));
    }
}

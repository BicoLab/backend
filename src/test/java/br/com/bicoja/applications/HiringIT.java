package br.com.bicoja.applications;

import br.com.bicoja.IntegrationTest;
import br.com.bicoja.TestData;
import br.com.bicoja.notifications.NotificationSender;
import br.com.bicoja.payments.DevPaymentController;
import br.com.bicoja.payments.PaymentService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class HiringIT extends IntegrationTest {

    /** The controller only exists in the dev profile, so the test registers it. */
    @TestConfiguration
    static class DevEndpoints {

        @Bean
        DevPaymentController devPaymentController(PaymentService paymentService) {
            return new DevPaymentController(paymentService);
        }
    }

    @MockitoBean
    NotificationSender notifications;

    @Autowired
    PaymentService paymentService;

    private String client;
    private String chosen;
    private String other;
    private String jobId;
    private String chosenConversation;

    @BeforeEach
    void twoApplicants() throws Exception {
        client = activeUserToken(TestData.email());
        chosen = professionalToken();
        other = professionalToken();
        jobId = openJob(client);
        chosenConversation = applyTo(jobId, chosen);
        applyTo(jobId, other);
    }

    @Test
    void hire_returnsPix_jobStaysOpen() throws Exception {
        hire(client, chosen)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentId").isNotEmpty())
                .andExpect(jsonPath("$.pixCode", startsWith("000201")))
                .andExpect(jsonPath("$.expiresAt").isNotEmpty())
                .andExpect(jsonPath("$.amount").value(220.00));

        getAs(client, "/api/jobs/" + jobId)
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.payment.status").value("AWAITING_PAYMENT"))
                .andExpect(jsonPath("$.payment.amount").value(220.00))
                .andExpect(jsonPath("$.payment.commission").value(11.00))
                .andExpect(jsonPath("$.payment.net").value(209.00));
        getAs(chosen, "/api/jobs/" + jobId).andExpect(jsonPath("$.payment").value(nullValue()));
    }

    @Test
    void pay_acceptsChosen_rejectsOthers_jobHired_paymentHeld() throws Exception {
        pay(hireChosen()).andExpect(status().isNoContent());

        getAs(client, "/api/jobs/" + jobId)
                .andExpect(jsonPath("$.status").value("HIRED"))
                .andExpect(jsonPath("$.hiredProfessional.id").value(idOf(chosen).toString()))
                .andExpect(jsonPath("$.payment.status").value("HELD"));
        getAs(chosen, "/api/applications/mine").andExpect(jsonPath("$[0].status").value("ACCEPTED"));
        getAs(other, "/api/applications/mine").andExpect(jsonPath("$[0].status").value("REJECTED"));
        verify(notifications).send(eq(idOf(chosen)), eq("Você foi contratado"), any());
        verify(notifications).send(eq(idOf(other)), eq("Pedido preenchido"), any());
    }

    @Test
    void pay_twice_returns409() throws Exception {
        String paymentId = hireChosen();
        pay(paymentId).andExpect(status().isNoContent());

        pay(paymentId).andExpect(status().isConflict());
    }

    @Test
    void pay_unknownPayment_returns404() throws Exception {
        pay(UUID.randomUUID().toString()).andExpect(status().isNotFound());
    }

    @Test
    void pay_afterJobCanceled_returns409() throws Exception {
        String paymentId = hireChosen();
        postAs(client, "/api/jobs/" + jobId + "/cancel", "").andExpect(status().isOk());

        pay(paymentId).andExpect(status().isConflict());

        assertEquals(List.of("CANCELED"),
                db.queryForList("select status from jobs where id = ?", String.class, UUID.fromString(jobId)));
    }

    @Test
    void hire_whileChargePending_returns409() throws Exception {
        hireChosen();

        hire(client, other)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Já existe um pagamento em andamento para este pedido"));
        assertEquals(1, paymentStatuses().size());
    }

    @Test
    void pay_after30Min_returns409_andCanHireAgain() throws Exception {
        String paymentId = hireChosen();
        letChargeRunOut(paymentId);

        pay(paymentId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Este Pix expirou. Escolha o profissional de novo para gerar outro."));

        hire(client, chosen).andExpect(status().isOk());
        assertEquals(List.of("EXPIRED", "AWAITING_PAYMENT"), paymentStatuses());
        pay(paymentId).andExpect(status().isConflict());
    }

    @Test
    void expireCharges_expiresOnlyTheOnesPastTheDeadline() throws Exception {
        String late = hireChosen();
        letChargeRunOut(late);
        jobId = openJob(client);
        applyTo(jobId, chosen);
        String inTime = hireChosen();

        assertTrue(paymentService.expireCharges() >= 1);

        assertEquals("EXPIRED", paymentStatus(late));
        assertEquals("AWAITING_PAYMENT", paymentStatus(inTime));
    }

    @Test
    void hire_whenJobNotOpen_returns409_andNoSecondPayment() throws Exception {
        pay(hireChosen()).andExpect(status().isNoContent());

        hire(client, other)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Este pedido não está mais aberto"));
        assertEquals(List.of("HELD"), paymentStatuses());
    }

    @Test
    void hire_byOtherUser_returns403() throws Exception {
        hire(other, chosen).andExpect(status().isForbidden());
        assertTrue(paymentStatuses().isEmpty());
    }

    @Test
    void hire_applicationOfAnotherJob_returns404() throws Exception {
        String anotherJob = openJob(client);
        applyTo(anotherJob, chosen);
        String foreignApplication = applicationId(anotherJob, chosen);

        postAs(client, "/api/jobs/" + jobId + "/hire/" + foreignApplication, "").andExpect(status().isNotFound());
    }

    @Test
    void hire_professionalWhoLostAccess_returns403() throws Exception {
        db.update("update users set status = 'REJECTED' where id = ?", idOf(chosen));

        hire(client, chosen)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Este profissional não pode ser contratado no momento"));
        assertTrue(paymentStatuses().isEmpty());
    }

    @Test
    void jobDetail_revealsPhoneAndAddressOnlyAfterPayment() throws Exception {
        String paymentId = hireChosen();
        getAs(chosen, "/api/jobs/" + jobId)
                .andExpect(jsonPath("$.addressText").value(nullValue()))
                .andExpect(jsonPath("$.counterpartPhone").value(nullValue()));
        getAs(client, "/api/jobs/" + jobId).andExpect(jsonPath("$.counterpartPhone").value(nullValue()));

        pay(paymentId).andExpect(status().isNoContent());

        getAs(chosen, "/api/jobs/" + jobId)
                .andExpect(jsonPath("$.addressText").value("Rua Rui Barbosa, 210"))
                .andExpect(jsonPath("$.counterpartPhone").value("65999887766"));
        getAs(client, "/api/jobs/" + jobId).andExpect(jsonPath("$.counterpartPhone").value("65999887766"));
        getAs(other, "/api/jobs/" + jobId).andExpect(status().isForbidden());
    }

    @Test
    void messages_afterPayment_allowPhoneNumbers() throws Exception {
        String path = "/api/conversations/" + chosenConversation + "/messages";
        String phone = "{\"text\":\"Me liga: 65 99118-1188\"}";
        String paymentId = hireChosen();
        postAs(client, path, phone).andExpect(status().isUnprocessableContent());

        pay(paymentId).andExpect(status().isNoContent());

        postAs(client, path, phone).andExpect(status().isCreated());
        postAs(chosen, path, phone).andExpect(status().isCreated());
    }

    private ResultActions hire(String clientToken, String professionalToken) throws Exception {
        return postAs(clientToken, "/api/jobs/" + jobId + "/hire/" + applicationId(jobId, professionalToken), "");
    }

    /** Chooses the first applicant and returns the id of the payment. */
    private String hireChosen() throws Exception {
        String body = hire(client, chosen).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        return JsonPath.read(body, "$.paymentId");
    }

    private ResultActions pay(String paymentId) throws Exception {
        return postAs(client, "/api/dev/payments/" + paymentId + "/paid", "");
    }

    private String applicationId(String job, String professionalToken) throws Exception {
        return db.queryForObject("select id from job_applications where job_id = ? and professional_id = ?",
                String.class, UUID.fromString(job), idOf(professionalToken));
    }

    private void letChargeRunOut(String paymentId) {
        db.update("update payments set expires_at = now() - interval '1 second' where id = ?",
                UUID.fromString(paymentId));
    }

    private String paymentStatus(String paymentId) {
        return db.queryForObject("select status from payments where id = ?", String.class, UUID.fromString(paymentId));
    }

    private List<String> paymentStatuses() {
        return db.queryForList("select status from payments where job_id = ? order by created_at", String.class,
                UUID.fromString(jobId));
    }
}

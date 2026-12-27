package br.com.bicoja.applications;

import br.com.bicoja.IntegrationTest;
import br.com.bicoja.TestData;
import br.com.bicoja.notifications.NotificationSender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.UUID;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ApplicationIT extends IntegrationTest {

    @MockitoBean
    NotificationSender notifications;

    private String client;
    private String jobId;

    @BeforeEach
    void postJob() throws Exception {
        client = activeUserToken(TestData.email());
        jobId = openJob(client);
    }

    @Test
    void apply_withoutProfile_returns403() throws Exception {
        postAs(activeUserToken(TestData.email()), applyPath(), "{}").andExpect(status().isForbidden());
    }

    @Test
    void apply_byRejectedUser_returns403() throws Exception {
        String professional = professionalToken();
        db.update("update users set status = 'REJECTED' where id = ?", idOf(professional));

        postAs(professional, applyPath(), "{}").andExpect(status().isForbidden());
    }

    @Test
    void apply_ownJob_returns422() throws Exception {
        addProfile(client);

        postAs(client, applyPath(), "{}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("Você não pode se candidatar ao seu próprio pedido"));
    }

    @Test
    void apply_twice_returns409() throws Exception {
        String professional = professionalToken();
        applyTo(jobId, professional);

        postAs(professional, applyPath(), "{}").andExpect(status().isConflict());
    }

    @Test
    void apply_jobNoLongerOpen_returns409() throws Exception {
        postAs(client, "/api/jobs/" + jobId + "/cancel", "").andExpect(status().isOk());

        postAs(professionalToken(), applyPath(), "{}").andExpect(status().isConflict());
    }

    @Test
    void apply_unknownJob_returns404() throws Exception {
        postAs(professionalToken(), "/api/jobs/" + UUID.randomUUID() + "/apply", "{}")
                .andExpect(status().isNotFound());
    }

    @Test
    void apply_opensConversationWithFirstMessage() throws Exception {
        String professional = professionalToken();

        String conversationId = applyTo(jobId, professional);

        getAs(professional, "/api/conversations/" + conversationId + "/messages")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].text", contains("Posso fazer sábado")))
                .andExpect(jsonPath("$[0].mine").value(true));
        verify(notifications).send(eq(idOf(client)), eq("Novo candidato"), ArgumentMatchers.contains("Pintura do muro da frente"));
    }

    @Test
    void apply_withoutBody_opensEmptyConversation() throws Exception {
        String professional = professionalToken();

        postAs(professional, applyPath(), "")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("APPLIED"))
                .andExpect(jsonPath("$.keys()", hasSize(3)));

        getAs(professional, "/api/conversations")
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].lastMessage").value(nullValue()));
    }

    @Test
    void apply_firstMessageWithPhone_returns422_andNothingSaved() throws Exception {
        String professional = professionalToken();

        postAs(professional, applyPath(), "{\"message\":\"Me liga: 65 99118-1188\"}")
                .andExpect(status().isUnprocessableContent());

        assertEquals(0, db.queryForObject(
                "select count(*) from job_applications where job_id = ?", Integer.class, UUID.fromString(jobId)));
        getAs(professional, "/api/conversations").andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void listForJob_showsApplicantsToTheOwnerOnly() throws Exception {
        String first = professionalToken();
        String conversationId = applyTo(jobId, first);
        String second = professionalToken();
        postAs(second, applyPath(), "{}").andExpect(status().isCreated());
        // The client writing first must not pass for the applicant's first message.
        String secondConversation = db.queryForObject(
                "select conversation_id from job_applications where professional_id = ?", String.class, idOf(second));
        postAs(client, "/api/conversations/" + secondConversation + "/messages", "{\"text\":\"Tem experiência?\"}")
                .andExpect(status().isCreated());

        getAs(client, "/api/jobs/" + jobId + "/applications")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].professional.id", contains(idOf(first).toString(), idOf(second).toString())))
                .andExpect(jsonPath("$[0].status").value("APPLIED"))
                .andExpect(jsonPath("$[0].professional.name").value("Maria S."))
                .andExpect(jsonPath("$[0].professional.neighborhood").value("Boa Esperança"))
                .andExpect(jsonPath("$[0].asProfessional.count").value(0))
                .andExpect(jsonPath("$[0].distanceKm").value(2.2))
                .andExpect(jsonPath("$[0].skills", contains("Pintura")))
                .andExpect(jsonPath("$[0].firstMessage").value("Posso fazer sábado"))
                .andExpect(jsonPath("$[0].conversationId").value(conversationId))
                .andExpect(jsonPath("$[1].firstMessage").value(nullValue()))
                .andExpect(content().string(not(containsString("65999887766"))));
        getAs(first, "/api/jobs/" + jobId + "/applications").andExpect(status().isForbidden());
    }

    @Test
    void mine_returnsMyApplicationsNewestFirst() throws Exception {
        String professional = professionalToken();
        applyTo(jobId, professional);
        String newerJob = openJob(client);
        String conversationId = applyTo(newerJob, professional);
        applyTo(jobId, professionalToken());

        getAs(professional, "/api/applications/mine")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].job.id", contains(newerJob, jobId)))
                .andExpect(jsonPath("$[0].status").value("APPLIED"))
                .andExpect(jsonPath("$[0].conversationId").value(conversationId));
    }

    @Test
    void jobDetail_showsMyApplicationAndTheCount() throws Exception {
        String professional = professionalToken();
        String conversationId = applyTo(jobId, professional);

        getAs(professional, "/api/jobs/" + jobId)
                .andExpect(jsonPath("$.myRole").value("VIEWER"))
                .andExpect(jsonPath("$.myApplication.status").value("APPLIED"))
                .andExpect(jsonPath("$.myApplication.conversationId").value(conversationId))
                .andExpect(jsonPath("$.applicantsCount").value(1));
        getAs(client, "/api/jobs/" + jobId)
                .andExpect(jsonPath("$.myApplication").value(nullValue()))
                .andExpect(jsonPath("$.applicantsCount").value(1));
    }

    private String applyPath() {
        return "/api/jobs/" + jobId + "/apply";
    }
}

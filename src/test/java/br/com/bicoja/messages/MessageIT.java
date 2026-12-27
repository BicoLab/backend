package br.com.bicoja.messages;

import br.com.bicoja.IntegrationTest;
import br.com.bicoja.TestData;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import java.util.UUID;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MessageIT extends IntegrationTest {

    private static final String PHONE = "Me liga: 65 99118-1188";

    private String client;
    private String professional;
    private String jobId;
    private String conversationId;

    /** The professional applied with "Posso fazer sábado". */
    @BeforeEach
    void openConversation() throws Exception {
        client = activeUserToken(TestData.email());
        professional = professionalToken();
        jobId = openJob(client);
        conversationId = applyTo(jobId, professional);
    }

    @Test
    void send_byBothSides_returns201() throws Exception {
        send(client, "  Pode vir às 7h?  ")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.text").value("Pode vir às 7h?"))
                .andExpect(jsonPath("$.mine").value(true))
                .andExpect(jsonPath("$.sentAt").isNotEmpty());
        send(professional, "Posso").andExpect(status().isCreated());

        messages(client, "")
                .andExpect(jsonPath("$[*].text", contains("Posso fazer sábado", "Pode vir às 7h?", "Posso")))
                .andExpect(jsonPath("$[*].mine", contains(false, true, false)));
    }

    @Test
    void send_phoneBeforePayment_returns422_andNothingSaved() throws Exception {
        send(professional, PHONE)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("Telefone e redes sociais só aparecem depois do pagamento"));
        send(client, PHONE).andExpect(status().isUnprocessableContent());

        messages(client, "").andExpect(jsonPath("$[*].text", contains("Posso fazer sábado")));
    }

    @Test
    void send_phoneAfterHired_onlyTheHiredProfessionalMay() throws Exception {
        String other = professionalToken();
        String otherConversation = applyTo(jobId, other);
        hire(professional);

        send(professional, PHONE).andExpect(status().isCreated());
        postAs(other, "/api/conversations/" + otherConversation + "/messages", "{\"text\":\"" + PHONE + "\"}")
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void send_byStranger_returns403() throws Exception {
        String stranger = professionalToken();

        send(stranger, "Oi").andExpect(status().isForbidden());
        messages(stranger, "").andExpect(status().isForbidden());
        getAs(stranger, "/api/conversations").andExpect(jsonPath("$", empty()));
    }

    @Test
    void send_blankOrTooLong_returns400() throws Exception {
        send(client, "   ").andExpect(status().isBadRequest());
        send(client, "a".repeat(1001)).andExpect(status().isBadRequest());
        send(client, "a".repeat(1000)).andExpect(status().isCreated());
    }

    @Test
    void send_unknownConversation_returns404() throws Exception {
        postAs(client, "/api/conversations/" + UUID.randomUUID() + "/messages", "{\"text\":\"Oi\"}")
                .andExpect(status().isNotFound());
    }

    @Test
    void send_byReturnedAccount_onlyWhileHired() throws Exception {
        db.update("update users set status = 'REJECTED' where id = ?", idOf(professional));
        send(professional, "Oi").andExpect(status().isForbidden());

        hire(professional);

        send(professional, "Estou a caminho").andExpect(status().isCreated());
    }

    @Test
    void list_filterByRole_separatesHiringAndWorking() throws Exception {
        String otherClient = activeUserToken(TestData.email());
        addProfile(client);
        String working = applyTo(openJob(otherClient), client);

        getAs(client, "/api/conversations?role=CLIENT")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", contains(conversationId)))
                .andExpect(jsonPath("$[0].role").value("CLIENT"));
        getAs(client, "/api/conversations?role=PROFESSIONAL")
                .andExpect(jsonPath("$[*].id", contains(working)))
                .andExpect(jsonPath("$[0].role").value("PROFESSIONAL"));
        getAs(client, "/api/conversations").andExpect(jsonPath("$[*].id", contains(working, conversationId)));

        send(professional, "Oi").andExpect(status().isCreated());
        getAs(client, "/api/conversations").andExpect(jsonPath("$[*].id", contains(conversationId, working)));
    }

    @Test
    void list_showsJobOtherSideLastMessageAndUnread() throws Exception {
        send(professional, "Tenho os pincéis").andExpect(status().isCreated());

        getAs(client, "/api/conversations")
                .andExpect(jsonPath("$[0].job.id").value(jobId))
                .andExpect(jsonPath("$[0].job.title").value("Pintura do muro da frente"))
                .andExpect(jsonPath("$[0].job.status").value("OPEN"))
                .andExpect(jsonPath("$[0].other.id").value(idOf(professional).toString()))
                .andExpect(jsonPath("$[0].lastMessage.text").value("Tenho os pincéis"))
                .andExpect(jsonPath("$[0].lastMessage.mine").value(false))
                .andExpect(jsonPath("$[0].unread").value(2));
        getAs(professional, "/api/conversations")
                .andExpect(jsonPath("$[0].lastMessage.mine").value(true))
                .andExpect(jsonPath("$[0].unread").value(0));
    }

    @Test
    void list_showsPhoneOnlyWhileHired() throws Exception {
        getAs(client, "/api/conversations")
                .andExpect(jsonPath("$[0].contactUnlocked").value(false))
                .andExpect(jsonPath("$[0].otherPhone").value(nullValue()))
                .andExpect(content().string(not(containsString("65999887766"))));

        hire(professional);

        getAs(client, "/api/conversations")
                .andExpect(jsonPath("$[0].contactUnlocked").value(true))
                .andExpect(jsonPath("$[0].otherPhone").value("65999887766"));
    }

    @Test
    void messages_after_returnsOnlyNewer_andMarksRead() throws Exception {
        String sentAt = JsonPath.read(send(client, "Pode vir às 7h?")
                .andReturn().getResponse().getContentAsString(), "$.sentAt");
        send(professional, "Posso").andExpect(status().isCreated());
        getAs(client, "/api/conversations").andExpect(jsonPath("$[0].unread").value(2));

        messages(client, "?after=" + sentAt).andExpect(jsonPath("$[*].text", contains("Posso")));
        getAs(client, "/api/conversations").andExpect(jsonPath("$[0].unread").value(1));

        messages(client, "").andExpect(status().isOk());
        getAs(client, "/api/conversations").andExpect(jsonPath("$[0].unread").value(0));
        // Reading my own messages does not mark them as read by the other side.
        getAs(professional, "/api/conversations").andExpect(jsonPath("$[0].unread").value(1));
    }

    @Test
    void messages_invalidAfter_returns400() throws Exception {
        messages(client, "?after=ontem").andExpect(status().isBadRequest());
    }

    /** Hiring for real comes with the payment (task 8). */
    private void hire(String professionalToken) throws Exception {
        db.update("update jobs set status = 'HIRED', hired_professional_id = ? where id = ?",
                idOf(professionalToken), UUID.fromString(jobId));
    }

    private ResultActions send(String token, String text) throws Exception {
        return postAs(token, "/api/conversations/" + conversationId + "/messages", "{\"text\":\"" + text + "\"}");
    }

    private ResultActions messages(String token, String query) throws Exception {
        return getAs(token, "/api/conversations/" + conversationId + "/messages" + query);
    }
}

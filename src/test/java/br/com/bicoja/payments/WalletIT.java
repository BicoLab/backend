package br.com.bicoja.payments;

import br.com.bicoja.IntegrationTest;
import br.com.bicoja.TestData;
import br.com.bicoja.shared.error.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class WalletIT extends IntegrationTest {

    @Autowired
    WalletService walletService;

    private String professional;

    @BeforeEach
    void walletWith190() throws Exception {
        professional = professionalToken();
        String jobId = openJob(activeUserToken(TestData.email()));
        walletService.credit(idOf(professional), new BigDecimal("190.00"), UUID.fromString(jobId),
                WalletEntryType.JOB_PAYMENT);
    }

    @Test
    void withdraw_partial_reducesBalance() throws Exception {
        withdraw("50.50").andExpect(status().isNoContent());

        getAs(professional, "/api/wallet")
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("\"balance\":139.50")))
                .andExpect(jsonPath("$.entries", hasSize(2)))
                .andExpect(jsonPath("$.entries[0].type").value("PIX_WITHDRAWAL"))
                .andExpect(jsonPath("$.entries[0].amount").value(-50.5))
                .andExpect(jsonPath("$.entries[0].jobId").value(nullValue()))
                .andExpect(jsonPath("$.entries[0].status").value("PAID"))
                .andExpect(jsonPath("$.entries[1].type").value("JOB_PAYMENT"));
    }

    @Test
    void withdraw_wholeBalance_leavesZero() throws Exception {
        withdraw("190").andExpect(status().isNoContent());

        expectBalance("0.00");
    }

    @Test
    void withdraw_moreThanBalance_returns422() throws Exception {
        withdraw("190.01")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("Saldo insuficiente"));

        expectBalance("190.00");
    }

    @Test
    void withdraw_zero_returns422() throws Exception {
        for (String amount : new String[] {"0", "-10"}) {
            withdraw(amount)
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.message").value("Informe um valor maior que zero"));
        }

        expectBalance("190.00");
    }

    @Test
    void withdraw_missingOrFractionOfCent_returns400() throws Exception {
        withdraw("null").andExpect(status().isBadRequest());
        withdraw("10.005").andExpect(status().isBadRequest());

        expectBalance("190.00");
    }

    @Test
    void withdraw_atTheSameTime_neverGoesBelowZero() throws Exception {
        UUID userId = idOf(professional);

        long paid = IntStream.range(0, 8).parallel().filter(i -> withdrawn(userId)).count();

        assertEquals(1, paid);
        expectBalance("90.00");
    }

    @Test
    void wallet_showsOnlyMyEntries() throws Exception {
        getAs(professionalToken(), "/api/wallet")
                .andExpect(status().isOk())
                .andExpect(content().json("{\"balance\":0.00,\"entries\":[]}"));
        mvc.perform(get("/api/wallet")).andExpect(status().isUnauthorized());
    }

    private boolean withdrawn(UUID userId) {
        try {
            walletService.withdraw(userId, new BigDecimal("100.00"));

            return true;
        } catch (ApiException insufficientBalance) {
            return false;
        }
    }

    private ResultActions withdraw(String amount) throws Exception {
        return postAs(professional, "/api/wallet/withdraw", "{\"amount\":" + amount + "}");
    }

    private void expectBalance(String balance) throws Exception {
        getAs(professional, "/api/wallet").andExpect(content().string(containsString("\"balance\":" + balance)));
    }
}

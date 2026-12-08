package br.com.bicoja;

import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ApplicationIT extends IntegrationTest {

    @Test
    void appStarts_andUnknownApiRouteIsNotA500() throws Exception {
        int code = mvc.perform(get("/api/does-not-exist")).andReturn().getResponse().getStatus();
        org.junit.jupiter.api.Assertions.assertTrue(code == 401 || code == 404, "status was " + code);
    }
}

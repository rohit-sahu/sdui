package com.sdui.platform;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * V7: proves Flowable auto-configuration has not secured every endpoint.
 * This documents TODAY'S behaviour (no authentication). When S1 adds auth,
 * update these tests to expect 401 for journey endpoints.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {"sdui.uploads.dir=target/test-uploads", "sdui.config.cache-enabled=false"})
class EndpointReachabilityTest {

    @Autowired MockMvc mvc;

    @Test
    void productsAreReachableWithoutCredentials() throws Exception {
        mvc.perform(get("/api/v1/products")).andExpect(status().isOk());
    }

    @Test
    void healthIsReachableWithoutCredentials() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }
}

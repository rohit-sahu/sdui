package com.sdui.platform.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** S3: with limiting switched on, the fourth journey start in a minute gets 429. Other endpoints are untouched. */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "sdui.uploads.dir=target/test-uploads",
        "sdui.config.cache-enabled=false",
        "sdui.rate-limit.enabled=true",
        "sdui.rate-limit.start-per-minute=3"})
class RateLimitFilterTest {

    @Autowired MockMvc mvc;

    @Test
    void fourthStartInAMinuteIsRejected() throws Exception {
        for (int i = 0; i < 3; i++) {
            mvc.perform(post("/api/v1/journeys").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"productCode\":\"PERSONAL_LOAN\"}"))
                    .andExpect(status().isCreated());
        }
        mvc.perform(post("/api/v1/journeys").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productCode\":\"PERSONAL_LOAN\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"));
    }

    @Test
    void readEndpointsAreNotLimited() throws Exception {
        for (int i = 0; i < 6; i++) {
            mvc.perform(get("/api/v1/products")).andExpect(status().isOk());
        }
    }
}

package com.sdui.platform.journey;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** S13 (part): the audit row written while a request runs carries that request's correlation id. */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {"sdui.uploads.dir=target/test-uploads", "sdui.config.cache-enabled=false"})
class AuditCorrelationTest {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    @Test
    void auditRowCarriesTheRequestId() throws Exception {
        String requestId = "audit-test-" + UUID.randomUUID();   // 47 characters, accepted by CorrelationIdFilter
        mvc.perform(post("/api/v1/journeys").header("X-Request-Id", requestId)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"productCode\":\"PERSONAL_LOAN\"}"))
                .andExpect(status().isCreated());
        Integer n = jdbc.queryForObject(
                "select count(*) from sdui_journey_event where correlation_id = ? and event_type = 'START'", Integer.class, requestId);
        assertNotNull(n);
        assertTrue(n >= 1, "expected a START audit row with the request id, found " + n);
    }
}

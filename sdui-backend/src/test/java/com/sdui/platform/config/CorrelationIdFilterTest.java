package com.sdui.platform.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** S13/O3 (part): a correlation id is generated, echoed when safe, and replaced when not. */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {"sdui.uploads.dir=target/test-uploads", "sdui.config.cache-enabled=false"})
class CorrelationIdFilterTest {

    @Autowired MockMvc mvc;

    @Test
    void generatesAnIdWhenNoneIsSent() throws Exception {
        String id = mvc.perform(get("/api/v1/products")).andExpect(status().isOk())
                .andReturn().getResponse().getHeader("X-Request-Id");
        assertEquals(36, id.length());
    }

    @Test
    void echoesASafeIncomingId() throws Exception {
        String id = mvc.perform(get("/api/v1/products").header("X-Request-Id", "abc-12345.xyz"))
                .andReturn().getResponse().getHeader("X-Request-Id");
        assertEquals("abc-12345.xyz", id);
    }

    @Test
    void replacesAnUnsafeIncomingId() throws Exception {
        String id = mvc.perform(get("/api/v1/products").header("X-Request-Id", "bad id with spaces"))
                .andReturn().getResponse().getHeader("X-Request-Id");
        assertNotEquals("bad id with spaces", id);
        assertEquals(36, id.length());
    }
}

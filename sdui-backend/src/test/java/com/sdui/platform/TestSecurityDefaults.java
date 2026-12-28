package com.sdui.platform;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * Test-only: every MockMvc request runs as user "test-user-1", so the existing flow tests keep working now that journeys need
 * a signed-in owner. A test that needs another user or no user says so explicitly:
 *   .with(jwt().jwt(j -> j.subject("user-b")))      another user
 *   .with(SecurityMockMvcRequestPostProcessors.anonymous())      nobody
 * This is a plain @Configuration on purpose: component scanning picks it up for every @SpringBootTest.
 */
@Configuration
public class TestSecurityDefaults {

    public static final String DEFAULT_SUBJECT = "test-user-1";

    @Bean
    MockMvcBuilderCustomizer authenticatedByDefault() {
        return builder -> builder.defaultRequest(
                MockMvcRequestBuilders.get("/").with(jwt().jwt(j -> j.subject(DEFAULT_SUBJECT))));
    }
}

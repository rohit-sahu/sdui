package com.sdui.platform.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.sdui.platform.journey.JourneyEntity;
import com.sdui.platform.journey.JourneyStore;
import com.sdui.platform.json.Jn;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** S1/S2: journeys need a signed-in user, and only their owner can read or change them. */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {"sdui.uploads.dir=target/test-uploads", "sdui.config.cache-enabled=false"})
class AuthenticationTest {

    private static final String START = "{\"productCode\":\"PERSONAL_LOAN\"}";

    @Autowired MockMvc mvc;
    @Autowired JourneyStore store;
    @Autowired JdbcTemplate jdbc;

    private static RequestPostProcessor as(String sub) {
        return jwt().jwt(j -> j.subject(sub));
    }

    private String startAs(String sub) throws Exception {
        String body = mvc.perform(post("/api/v1/journeys").with(as(sub)).contentType(MediaType.APPLICATION_JSON).content(START))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return Jn.MAPPER.readTree(body).at("/journey/id").asText();
    }

    private static MockMultipartFile pdf() {
        return new MockMultipartFile("file", "id.pdf", "application/pdf", "%PDF-1.4 test".getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void journeyEndpointsRequireSignIn() throws Exception {
        String id = UUID.randomUUID().toString();
        mvc.perform(post("/api/v1/journeys").with(anonymous()).contentType(MediaType.APPLICATION_JSON).content(START))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/journeys/" + id + "/current").with(anonymous())).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/v1/journeys/" + id + "/draft").with(anonymous())
                .contentType(MediaType.APPLICATION_JSON).content("{\"data\":{}}")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/journeys/" + id + "/validate").with(anonymous())
                .contentType(MediaType.APPLICATION_JSON).content("{\"ref\":\"pan-verify\",\"value\":\"ABCDE1234F\",\"data\":{}}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(multipart("/api/v1/journeys/" + id + "/documents").file(pdf()).with(anonymous()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void aMalformedBearerTokenIsRejected() throws Exception {
        mvc.perform(get("/api/v1/journeys/" + UUID.randomUUID() + "/current").with(anonymous())
                        .header("Authorization", "Bearer not-a-real-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void referenceDataAndHealthStayPublic() throws Exception {
        mvc.perform(get("/api/v1/products").with(anonymous())).andExpect(status().isOk());
        mvc.perform(get("/api/v1/datasources/states").param("country", "US").with(anonymous())).andExpect(status().isOk());
        mvc.perform(get("/actuator/health").with(anonymous())).andExpect(status().isOk());
    }

    @Test
    void unknownPathsAreNotOpen() throws Exception {
        mvc.perform(get("/internal/anything").with(anonymous())).andExpect(status().isUnauthorized());
    }

    @Test
    void theOwnerCanResumeAndGetsAFreshStepToken() throws Exception {
        String id = startAs("user-a");
        String body = mvc.perform(get("/api/v1/journeys/" + id + "/current").with(as("user-a")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertFalse(Jn.MAPPER.readTree(body).at("/screen/stepToken").asText().isBlank());
    }

    @Test
    void theJourneyStoresItsOwner() throws Exception {
        String id = startAs("user-a");
        String owner = jdbc.queryForObject("select owner_sub from sdui_journey where id = ?", String.class, id);
        assertEquals("user-a", owner);
    }

    @Test
    void anotherUserCannotReadOrChangeTheJourney() throws Exception {
        String id = startAs("user-a");
        String task = Jn.MAPPER.readTree(mvc.perform(get("/api/v1/journeys/" + id + "/current").with(as("user-a")))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)).at("/screen/taskId").asText();
        RequestPostProcessor b = as("user-b");

        mvc.perform(get("/api/v1/journeys/" + id + "/current").with(b)).andExpect(status().isNotFound());
        mvc.perform(put("/api/v1/journeys/" + id + "/draft").with(b)
                .contentType(MediaType.APPLICATION_JSON).content("{\"data\":{}}")).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/journeys/" + id + "/validate").with(b)
                .contentType(MediaType.APPLICATION_JSON).content("{\"ref\":\"pan-verify\",\"value\":\"ABCDE1234F\",\"data\":{}}"))
                .andExpect(status().isNotFound());
        mvc.perform(multipart("/api/v1/journeys/" + id + "/documents").file(pdf()).with(b)).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/journeys/" + id + "/steps/" + task + "/submit").with(b)
                .contentType(MediaType.APPLICATION_JSON).content("{\"actionId\":\"next\",\"data\":{}}"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/journeys/" + id + "/back").with(b)
                .contentType(MediaType.APPLICATION_JSON).content("{\"taskId\":\"" + task + "\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void aForeignJourneyAndAnUnknownIdLookTheSame() throws Exception {
        String id = startAs("user-a");
        var foreign = mvc.perform(get("/api/v1/journeys/" + id + "/current").with(as("user-b"))).andReturn().getResponse();
        var unknown = mvc.perform(get("/api/v1/journeys/" + UUID.randomUUID() + "/current").with(as("user-b"))).andReturn().getResponse();
        assertEquals(unknown.getStatus(), foreign.getStatus());
        assertEquals(unknown.getContentAsString(StandardCharsets.UTF_8), foreign.getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    void aJourneyWithoutAnOwnerCannotBeOpenedByAnyone() throws Exception {
        String id = UUID.randomUUID().toString();
        store.save(new JourneyEntity(id, "PERSONAL_LOAN", "WEB", "en-IN"));   // like a row from before authentication existed
        mvc.perform(get("/api/v1/journeys/" + id + "/current").with(as("user-a"))).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/journeys/" + id + "/current")).andExpect(status().isNotFound());   // default test user too
    }
}

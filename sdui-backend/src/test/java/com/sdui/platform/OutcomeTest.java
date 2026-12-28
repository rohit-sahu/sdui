package com.sdui.platform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.sdui.platform.json.Jn;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** B8: COMPLETED says whether the application was approved or rejected. */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {"sdui.uploads.dir=target/test-uploads", "sdui.config.cache-enabled=false"})
class OutcomeTest {

    @Autowired MockMvc mvc;

    private JsonNode startScreen;

    @Test
    void approvedJourneyReportsApproved() throws Exception {
        String journeyId = start();
        JsonNode review = submitDetails(journeyId, 40000);
        assertEquals("review", review.at("/screen/screenId").asText());
        JsonNode confirmation = submit(journeyId, review.path("screen"), "{}");
        assertEquals("confirmation", confirmation.at("/screen/screenId").asText());
        JsonNode done = submit(journeyId, confirmation.path("screen"), "{}");
        assertEquals("COMPLETED", done.path("status").asText());
        assertEquals("APPROVED", done.path("outcome").asText());
        assertEquals("APPROVED", current(journeyId).path("outcome").asText(), "resuming a finished journey must report it too");
    }

    @Test
    void rejectedJourneyReportsRejected() throws Exception {
        String journeyId = start();
        JsonNode rejected = submitDetails(journeyId, 15000);
        assertEquals("rejected", rejected.at("/screen/screenId").asText());
        JsonNode done = submit(journeyId, rejected.path("screen"), "{}");
        assertEquals("COMPLETED", done.path("status").asText());
        assertEquals("REJECTED", done.path("outcome").asText());
    }

    // ---- helpers

    private static String submitActionId(JsonNode screen) {
        for (JsonNode a : screen.path("actions")) {
            String t = a.path("type").asText();
            if ("SUBMIT".equals(t) || "NAVIGATE".equals(t)) {
                return a.path("id").asText();
            }
        }
        throw new AssertionError("no submit action on screen " + screen.path("screenId").asText());
    }

    private JsonNode submit(String journeyId, JsonNode screen, String data) throws Exception {
        String url = "/api/v1/journeys/%s/steps/%s/submit".formatted(journeyId, screen.path("taskId").asText());
        String body = "{\"actionId\":\"%s\",\"data\":%s}".formatted(submitActionId(screen), data);
        return post(url, body, screen.path("stepToken").asText());
    }

    private String start() throws Exception {
        JsonNode r = post("/api/v1/journeys", "{\"productCode\":\"PERSONAL_LOAN\"}", null);
        startScreen = r.path("screen");
        return r.at("/journey/id").asText();
    }

    private JsonNode submitDetails(String journeyId, int income) throws Exception {
        String data = """
                {"applicant":{"fullName":"Asha Rao","dob":"1990-05-10","mobile":"9876543210","pan":"ABCDE1234F",
                    "address":{"country":"IN","state":"KA"},"employmentType":"SALARIED","companyName":"Acme","monthlyIncome":%d},
                  "loan":{"amount":200000,"tenure":36},
                  "nominees":[{"name":"Ravi","share":100}],
                  "documents":{"idProof":%s},
                  "consents":{"terms":true}}""".formatted(income, upload(journeyId).toString());
        return submit(journeyId, startScreen, data);
    }

    private JsonNode current(String journeyId) throws Exception {
        String s = mvc.perform(MockMvcRequestBuilders.get("/api/v1/journeys/" + journeyId + "/current"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return Jn.MAPPER.readTree(s);
    }

    private JsonNode post(String url, String json, String token) throws Exception {
        MockHttpServletRequestBuilder rb = MockMvcRequestBuilders.post(url).contentType(MediaType.APPLICATION_JSON).content(json);
        if (token != null) {
            rb = rb.header("X-Step-Token", token);
        }
        String s = mvc.perform(rb).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return Jn.MAPPER.readTree(s);
    }

    private JsonNode upload(String journeyId) throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "id.pdf", "application/pdf",
                "%PDF-1.4 test".getBytes(StandardCharsets.UTF_8));
        String s = mvc.perform(MockMvcRequestBuilders.multipart("/api/v1/journeys/" + journeyId + "/documents")
                        .file(file).param("documentType", "ID_PROOF"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return Jn.MAPPER.readTree(s);
    }
}

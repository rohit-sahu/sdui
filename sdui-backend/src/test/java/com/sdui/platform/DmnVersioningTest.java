package com.sdui.platform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.sdui.platform.json.Jn;
import java.nio.charset.StandardCharsets;
import org.flowable.dmn.api.DmnDeployment;
import org.flowable.dmn.api.DmnRepositoryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * A2: BPMN versions are pinned by Flowable, but the DMN is deployed separately.
 * Question: does a journey that is already running evaluate the DMN version deployed AFTER it started?
 *
 * RESULT (confirmed, 2026-12-29): yes. Flowable evaluates the LATEST deployed version of a decision key, so a journey that is
 * already running uses a DMN deployed after it started. This test records that behaviour, so a Flowable upgrade that changes it
 * is noticed. The protection is DmnImmutabilityTest: a decision key is never edited, a new version gets a new key (ADR-0008).
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {"sdui.uploads.dir=target/test-uploads", "sdui.config.cache-enabled=false"})
class DmnVersioningTest {

    @Autowired MockMvc mvc;
    @Autowired DmnRepositoryService dmn;

    @Test
    void redeployingTheSameDecisionKeyChangesRunningJourneys() throws Exception {
        String v1 = new String(new ClassPathResource("dmn/loan-routing.dmn").getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        String v2 = v1.replace("\"REVIEW\"", "\"REJECT\"");   // v2 rejects every salaried applicant
        assertNotEquals(v1, v2, "test setup: the DMN text to change was not found");

        JsonNode started = post("/api/v1/journeys", "{\"productCode\":\"PERSONAL_LOAN\"}", null);
        String journeyId = started.at("/journey/id").asText();
        String taskId = started.at("/screen/taskId").asText();
        String token = started.at("/screen/stepToken").asText();
        JsonNode file = upload(journeyId);

        DmnDeployment d2 = dmn.createDeployment().name("a2-test-v2").addString("loan-routing-a2.dmn", v2).deploy();
        JsonNode result;
        try {
            result = post("/api/v1/journeys/%s/steps/%s/submit".formatted(journeyId, taskId), body(file), token);
        } finally {
            dmn.deleteDeployment(d2.getId());   // leave the shared in-memory database as we found it
        }

        String screen = result.at("/screen/screenId").asText();
        System.out.println("A2 RESULT: running journey routed to '" + screen + "' (review = pinned, rejected = latest DMN used)");
        assertEquals("rejected", screen,
                "Flowable no longer applies a newly deployed DMN to a running journey. Re-read ADR-0008 and revisit DmnImmutabilityTest.");
    }

    private static String body(JsonNode fileMeta) {
        return """
                {"actionId":"next","data":{
                  "applicant":{"fullName":"Asha Rao","dob":"1990-05-10","mobile":"9876543210","pan":"ABCDE1234F",
                    "address":{"country":"IN","state":"KA"},"employmentType":"SALARIED","companyName":"Acme","monthlyIncome":40000},
                  "loan":{"amount":200000,"tenure":36},
                  "nominees":[{"name":"Ravi","share":100}],
                  "documents":{"idProof":%s},
                  "consents":{"terms":true}}}
                """.formatted(fileMeta.toString());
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

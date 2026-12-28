package com.sdui.platform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** End-to-end: real Flowable process, real DMN table, real validation, in-memory H2. */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {"sdui.uploads.dir=target/test-uploads", "sdui.config.cache-enabled=false"})
class JourneyFlowTest {

    @Autowired
    MockMvc mvc;

    record Res(int status, JsonNode body) {}

    record Flow(String journeyId, String taskId, String token, Res result) {}

    private Res send(MockHttpServletRequestBuilder rb) throws Exception {
        MvcResult r = mvc.perform(rb).andReturn();
        String s = r.getResponse().getContentAsString(StandardCharsets.UTF_8);
        return new Res(r.getResponse().getStatus(), s.isBlank() ? null : Jn.MAPPER.readTree(s));
    }

    private Res post(String url, String json, String token) throws Exception {
        MockHttpServletRequestBuilder rb = MockMvcRequestBuilders.post(url).contentType(MediaType.APPLICATION_JSON).content(json);
        if (token != null) {
            rb = rb.header("X-Step-Token", token);
        }
        return send(rb);
    }

    private static String step(String journeyId, String taskId, String action) {
        return "/api/v1/journeys/%s/steps/%s/%s".formatted(journeyId, taskId, action);
    }

    private Res start(String product) throws Exception {
        Res r = post("/api/v1/journeys", "{\"productCode\":\"" + product + "\"}", null);
        assertEquals(201, r.status());
        return r;
    }

    private JsonNode upload(String journeyId) throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "id.pdf", "application/pdf",
                "%PDF-1.4 test".getBytes(StandardCharsets.UTF_8));
        Res r = send(MockMvcRequestBuilders.multipart("/api/v1/journeys/" + journeyId + "/documents")
                .file(file).param("documentType", "ID_PROOF"));
        assertEquals(200, r.status());
        return r.body();
    }

    private static String detailsBody(int income, String employmentType, JsonNode fileMeta) {
        return """
                {"actionId":"next","data":{
                  "applicant":{"fullName":"Asha Rao","dob":"1990-05-10","mobile":"9876543210","pan":"ABCDE1234F",
                    "address":{"country":"IN","state":"KA"},"employmentType":"%s","companyName":"Acme","monthlyIncome":%d},
                  "loan":{"amount":200000,"tenure":36},
                  "nominees":[{"name":"Ravi","share":100}],
                  "documents":{"idProof":%s},
                  "consents":{"terms":true},
                  "injected":{"evil":true}}}
                """.formatted(employmentType, income, fileMeta.toString());
    }

    private Flow submitDetails(int income, String employmentType) throws Exception {
        Res started = start("PERSONAL_LOAN");
        String journeyId = started.body().at("/journey/id").asText();
        String taskId = started.body().at("/screen/taskId").asText();
        String token = started.body().at("/screen/stepToken").asText();
        assertEquals("personal-details", started.body().at("/screen/screenId").asText());
        Res result = post(step(journeyId, taskId, "submit"), detailsBody(income, employmentType, upload(journeyId)), token);
        return new Flow(journeyId, taskId, token, result);
    }

    @Test
    void happyPathRoutesThroughReviewAndCompletes() throws Exception {
        Flow f = submitDetails(40000, "SALARIED");
        assertEquals(200, f.result().status());
        JsonNode review = f.result().body();
        assertEquals("review", review.at("/screen/screenId").asText());
        assertEquals(600, review.at("/screen/data/scoring/creditScore").asInt());
        double emi = review.at("/screen/data/loan/emi").asDouble();
        assertTrue(emi > 6600 && emi < 6800, "emi was " + emi);
        assertTrue(review.at("/screen/data/injected").isMissingNode(), "fields not on the screen must be dropped");

        String reviewTask = review.at("/screen/taskId").asText();
        Res confirmation = post(step(f.journeyId(), reviewTask, "submit"), "{\"actionId\":\"submit\",\"data\":{}}",
                review.at("/screen/stepToken").asText());
        assertEquals("confirmation", confirmation.body().at("/screen/screenId").asText());
        assertTrue(confirmation.body().at("/screen/data/application/ref").asText().startsWith("APP-"));

        Res done = post(step(f.journeyId(), confirmation.body().at("/screen/taskId").asText(), "submit"),
                "{\"actionId\":\"finish\",\"data\":{}}", confirmation.body().at("/screen/stepToken").asText());
        assertEquals("COMPLETED", done.body().get("status").asText());
    }

    @Test
    void invalidSubmitReturns422WithFieldErrors() throws Exception {
        Res started = start("PERSONAL_LOAN");
        String journeyId = started.body().at("/journey/id").asText();
        Res r = post(step(journeyId, started.body().at("/screen/taskId").asText(), "submit"),
                "{\"actionId\":\"next\",\"data\":{}}", started.body().at("/screen/stepToken").asText());
        assertEquals(422, r.status());
        boolean hasName = false;
        for (JsonNode e : r.body().get("errors")) {
            hasName |= "applicant.fullName".equals(e.get("path").asText());
        }
        assertTrue(hasName);
        assertEquals("personal-details", r.body().at("/screen/screenId").asText());
    }

    @Test
    void lowCreditScoreIsRejectedByTheDmnTable() throws Exception {
        Flow f = submitDetails(15000, "SALARIED");
        assertEquals("rejected", f.result().body().at("/screen/screenId").asText());
    }

    @Test
    void selfEmployedApplicantsAreRoutedToBusinessDetails() throws Exception {
        Flow f = submitDetails(40000, "SELF_EMPLOYED");
        assertEquals("business-details", f.result().body().at("/screen/screenId").asText());
    }

    @Test
    void backReturnsToThePreviousScreenAndKeepsData() throws Exception {
        Flow f = submitDetails(40000, "SALARIED");
        JsonNode review = f.result().body();
        Res back = post("/api/v1/journeys/" + f.journeyId() + "/back",
                "{\"taskId\":\"" + review.at("/screen/taskId").asText() + "\"}", review.at("/screen/stepToken").asText());
        assertEquals(200, back.status());
        assertEquals("personal-details", back.body().at("/screen/screenId").asText());
        assertEquals("Asha Rao", back.body().at("/screen/data/applicant/fullName").asText());
    }

    @Test
    void forgedOrReplayedStepTokenIsRejected() throws Exception {
        Res started = start("PERSONAL_LOAN");
        String journeyId = started.body().at("/journey/id").asText();
        String taskId = started.body().at("/screen/taskId").asText();
        Res forged = post(step(journeyId, taskId, "submit"), "{\"actionId\":\"next\",\"data\":{}}", "bogus");
        assertEquals(409, forged.status());

        Flow f = submitDetails(40000, "SALARIED");   // replaying the OLD task after it was completed
        Res replay = post(step(f.journeyId(), f.taskId(), "submit"), "{\"actionId\":\"next\",\"data\":{}}", f.token());
        assertEquals(409, replay.status());
    }

    @Test
    void secondProductRunsWithConfigurationOnly() throws Exception {
        Res started = start("AUTO_LOAN");
        assertEquals("personal-details", started.body().at("/screen/screenId").asText());
        assertEquals(404, post("/api/v1/journeys", "{\"productCode\":\"NOPE\"}", null).status());
    }

    @Test
    void dependentDataSourceIsFilteredByParent() throws Exception {
        Res r = send(MockMvcRequestBuilders.get("/api/v1/datasources/states").param("country", "US"));
        assertEquals(200, r.status());
        assertEquals(2, r.body().size());
        assertEquals(0, send(MockMvcRequestBuilders.get("/api/v1/datasources/states")).body().size());
        int traversal = send(MockMvcRequestBuilders.get("/api/v1/datasources/..%2Fsecret")).status();
        // 400 from the Spring Security firewall (encoded slash) or 404 from the controller: either way the probe is rejected
        assertTrue(traversal == 400 || traversal == 404, "a path traversal probe must be rejected, was " + traversal);
    }
}

package com.sdui.platform.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sdui.platform.journey.JourneyEntity;
import com.sdui.platform.journey.JourneyStore;
import com.sdui.platform.json.Jn;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** B1: a journey keeps the screens it started with, and pinning does not change what shipped config looks like. */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {"sdui.uploads.dir=target/test-uploads", "sdui.config.cache-enabled=false"})
class PinnedConfigTest {

    @Autowired MockMvc mvc;
    @Autowired PinnedConfig pinned;
    @Autowired ConfigCatalog catalog;
    @Autowired JourneyStore store;
    @Autowired ConfigBundleWriter writer;

    @Test
    void versionIsA64CharHashAndStable() {
        String v = pinned.currentVersion();
        assertEquals(64, v.length());
        assertEquals(v, pinned.currentVersion());
    }

    @Test
    void pinnedScreensEqualLiveScreensForShippedConfig() {
        String v = pinned.currentVersion();
        for (String product : List.of("PERSONAL_LOAN", "AUTO_LOAN")) {
            for (String screen : List.of("personal-details", "business-details", "review", "confirmation", "rejected")) {
                JourneyEntity e = new JourneyEntity(UUID.randomUUID().toString(), product, "WEB", "en-IN");
                e.setConfigVersion(v);
                assertEquals(catalog.screen(product, screen), pinned.screen(e, screen), product + "/" + screen);
            }
        }
    }

    @Test
    void journeyKeepsItsScreenAfterTheConfigChanges() throws Exception {
        // An "older" bundle: the live one plus a marker on personal-details.
        ObjectNode old = pinned.bundle(pinned.currentVersion()).deepCopy();
        ((ObjectNode) old.path("shared").path("personal-details")).put("pinnedMarker", "old");
        String oldHash = "test" + UUID.randomUUID().toString().replace("-", "");
        writer.ensure(oldHash, old.toString());

        String oldJourney = startJourney();
        JourneyEntity e = store.require(oldJourney);
        e.setConfigVersion(oldHash);
        store.save(e);
        String freshJourney = startJourney();

        assertEquals("old", currentScreen(oldJourney).path("pinnedMarker").asText(),
                "a journey pinned to an older bundle must render from that bundle");
        assertTrue(currentScreen(freshJourney).path("pinnedMarker").isMissingNode(),
                "a new journey must use the live configuration");
    }

    private String startJourney() throws Exception {
        String body = mvc.perform(post("/api/v1/journeys").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productCode\":\"PERSONAL_LOAN\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return Jn.MAPPER.readTree(body).at("/journey/id").asText();
    }

    private JsonNode currentScreen(String journeyId) throws Exception {
        String body = mvc.perform(get("/api/v1/journeys/" + journeyId + "/current"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return Jn.MAPPER.readTree(body).path("screen");
    }
}

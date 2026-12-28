package com.sdui.platform.flow;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sdui.platform.json.Jn;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

/** B4: same input reuses the result, changed input runs again, journeys do not share results. */
@SpringBootTest
@TestPropertySource(properties = {"sdui.uploads.dir=target/test-uploads", "sdui.config.cache-enabled=false"})
class StepResultStoreTest {

    @Autowired StepResultStore store;

    private JsonNode run(String journeyId, int income, AtomicInteger calls) {
        ObjectNode in = Jn.MAPPER.createObjectNode().put("monthlyIncome", income);
        return store.getOrCompute(journeyId, "creditCheck", in, () -> {
            calls.incrementAndGet();
            return Jn.MAPPER.createObjectNode().put("score", 400 + income / 200);
        });
    }

    @Test
    void sameInputReusesTheStoredResult() {
        String j = UUID.randomUUID().toString();
        AtomicInteger calls = new AtomicInteger();
        run(j, 40000, calls);
        JsonNode second = run(j, 40000, calls);
        assertEquals(1, calls.get());
        assertEquals(600, second.path("score").asInt());
    }

    @Test
    void changedInputRunsTheWorkAgain() {
        String j = UUID.randomUUID().toString();
        AtomicInteger calls = new AtomicInteger();
        run(j, 40000, calls);
        JsonNode changed = run(j, 60000, calls);
        assertEquals(2, calls.get());
        assertEquals(700, changed.path("score").asInt());
    }

    @Test
    void anotherJourneyDoesNotShareResults() {
        AtomicInteger calls = new AtomicInteger();
        run(UUID.randomUUID().toString(), 40000, calls);
        run(UUID.randomUUID().toString(), 40000, calls);
        assertEquals(2, calls.get());
    }
}

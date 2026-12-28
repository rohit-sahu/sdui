package com.sdui.platform.journey;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.fasterxml.jackson.databind.JsonNode;
import com.sdui.platform.api.ApiException;
import com.sdui.platform.json.Jn;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/** F1: unknown optional components are removed, unknown required ones block, no header changes nothing. */
class ClientCapabilitiesTest {

    private final ClientCapabilities caps = new ClientCapabilities();

    private static JsonNode json(String s) throws Exception {
        return Jn.MAPPER.readTree(s);
    }

    private static final String OPTIONAL_UNKNOWN = """
            {"screenId":"t","sections":[{"id":"c","type":"card","components":[
              {"id":"a","type":"text","bind":"a"},
              {"id":"n","type":"alert"}]}],"actions":[]}""";

    @Test
    void removesAnOptionalUnknownComponentWithoutTouchingTheSharedScreen() throws Exception {
        JsonNode screen = json(OPTIONAL_UNKNOWN);
        JsonNode adapted = caps.adapt(screen, Set.of("card", "text"));
        assertEquals(1, adapted.at("/sections/0/components").size());
        assertEquals("a", adapted.at("/sections/0/components/0/id").asText());
        assertEquals(2, screen.at("/sections/0/components").size(), "the shared screen must not be modified");
    }

    @Test
    void anUnknownRequiredComponentBlocksWith426() throws Exception {
        JsonNode screen = json("""
                {"screenId":"t","sections":[{"id":"r","type":"rating","bind":"r","required":true}],"actions":[]}""");
        ApiException e = assertThrows(ApiException.class, () -> caps.adapt(screen, Set.of("card", "text")));
        assertEquals(HttpStatus.UPGRADE_REQUIRED, e.status());
        assertEquals("CLIENT_UPDATE_REQUIRED", e.code());
    }

    @Test
    void aRequiredValidationRuleCountsAsRequired() throws Exception {
        JsonNode screen = json("""
                {"screenId":"t","sections":[{"id":"r","type":"rating","bind":"r",
                  "validations":[{"rule":"required","message":"x"}]}],"actions":[]}""");
        assertThrows(ApiException.class, () -> caps.adapt(screen, Set.of("card", "text")));
    }

    @Test
    void anUnknownContainerWithARequiredChildBlocks() throws Exception {
        JsonNode screen = json("""
                {"screenId":"t","sections":[{"id":"tabs","type":"tabs","components":[
                  {"id":"a","type":"text","bind":"a","required":true}]}],"actions":[]}""");
        assertThrows(ApiException.class, () -> caps.adapt(screen, Set.of("card", "text")));
    }

    @Test
    void anUnknownContainerWithOnlyOptionalChildrenIsRemoved() throws Exception {
        JsonNode screen = json("""
                {"screenId":"t","sections":[{"id":"tabs","type":"tabs","components":[
                  {"id":"a","type":"text","bind":"a"}]},{"id":"b","type":"text","bind":"b"}],"actions":[]}""");
        JsonNode adapted = caps.adapt(screen, Set.of("card", "text"));
        assertEquals(1, adapted.path("sections").size());
        assertEquals("b", adapted.at("/sections/0/id").asText());
    }

    @Test
    void whenEverythingIsKnownTheSameInstanceIsReturned() throws Exception {
        JsonNode screen = json(OPTIONAL_UNKNOWN);
        assertSame(screen, caps.adapt(screen, Set.of("card", "text", "alert")));
    }

    @Test
    void noHeaderMeansNoChange() throws Exception {
        JsonNode screen = json(OPTIONAL_UNKNOWN);
        assertSame(screen, caps.adapt(screen, null));
    }

    @Test
    void headerParsingKeepsOnlySafeTokens() {
        assertNull(ClientCapabilities.parse(null));
        assertNull(ClientCapabilities.parse("   "));
        assertNull(ClientCapabilities.parse("!!!,???"));
        assertEquals(Set.of("text", "card"), ClientCapabilities.parse("text, bad token!,card"));
    }
}

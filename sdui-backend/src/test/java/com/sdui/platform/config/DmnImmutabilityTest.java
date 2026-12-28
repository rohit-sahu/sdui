package com.sdui.platform.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.sdui.platform.json.Jn;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/**
 * A2: Flowable evaluates the LATEST deployed version of a decision key, also for journeys that are already running
 * (confirmed by DmnVersioningTest). So a decision key is frozen: once released it is never edited. A change is a new file with a new
 * decision id, and a new BPMN version that points at it. Running journeys keep their BPMN version, so they keep the old key.
 * See ADR-0008. No Spring context is needed.
 */
class DmnImmutabilityTest {

    private static final Pattern DECISION_ID = Pattern.compile("<decision\\s+id=\"([^\"]+)\"");
    private static final Pattern BPMN_REFERENCE = Pattern.compile(
            "name=\"decisionTableReferenceKey\"\\s*>\\s*<flowable:string>\\s*(?:<!\\[CDATA\\[)?\\s*([^<\\]\\s]+)");

    private final PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();

    @Test
    void everyDmnFileIsListedAndNeverChanged() throws Exception {
        JsonNode manifest = Jn.MAPPER.readTree(getClass().getResourceAsStream("/dmn-manifest.json"));
        Map<String, JsonNode> frozen = new HashMap<>();
        for (JsonNode e : manifest.path("frozen")) {
            frozen.put(e.path("file").asText(), e);
        }
        List<String> problems = new ArrayList<>();
        Set<String> seen = new HashSet<>();

        for (Resource r : resolver.getResources("classpath*:dmn/*.dmn")) {
            String name = r.getFilename();
            seen.add(name);
            String text = read(r);
            String key = decisionKey(text);
            String hash = sha256(text);
            JsonNode entry = frozen.get(name);
            if (entry == null) {
                problems.add(name + " is not in dmn-manifest.json. Add this line to it: "
                        + "{ \"file\": \"" + name + "\", \"decisionKey\": \"" + key + "\", \"sha256\": \"" + hash + "\" }");
                continue;
            }
            if (!entry.path("decisionKey").asText().equals(key)) {
                problems.add(name + " now has decision id '" + key + "' but the manifest says '" + entry.path("decisionKey").asText() + "'.");
            }
            if (!entry.path("sha256").asText().equals(hash)) {
                problems.add(name + " was changed after it was released (A2). Running journeys would use the new rules. "
                        + "Restore the file, copy it to a new name, give the decision a new id (for example " + key + "_v2), "
                        + "point the new BPMN version at it and list it in dmn-manifest.json. Actual sha256 is " + hash + ".");
            }
        }
        for (String name : frozen.keySet()) {
            if (!seen.contains(name)) {
                problems.add(name + " is listed in dmn-manifest.json but missing. Journeys on an older BPMN version still need it.");
            }
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    @Test
    void decisionKeysAreUniqueAcrossFiles() throws Exception {
        Set<String> keys = new HashSet<>();
        for (Resource r : resolver.getResources("classpath*:dmn/*.dmn")) {
            String key = decisionKey(read(r));
            assertTrue(keys.add(key), "decision id '" + key + "' is used by more than one DMN file");
        }
        assertFalse(keys.isEmpty(), "no DMN files found");
    }

    @Test
    void everyDecisionReferencedByABpmnFileExists() throws Exception {
        Set<String> keys = new HashSet<>();
        for (Resource r : resolver.getResources("classpath*:dmn/*.dmn")) {
            keys.add(decisionKey(read(r)));
        }
        for (Resource r : resolver.getResources("classpath*:processes/*.bpmn20.xml")) {
            Matcher m = BPMN_REFERENCE.matcher(read(r));
            while (m.find()) {
                assertTrue(keys.contains(m.group(1)),
                        r.getFilename() + " references decision '" + m.group(1) + "', which no DMN file defines. Known: " + keys);
            }
        }
    }

    private static String decisionKey(String dmnText) {
        Matcher m = DECISION_ID.matcher(dmnText);
        assertTrue(m.find(), "no <decision id=...> in a DMN file");
        return m.group(1);
    }

    private static String read(Resource r) throws Exception {
        try (InputStream in = r.getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** Hash over the text without carriage returns, so a Windows checkout gives the same value. */
    private static String sha256(String text) throws Exception {
        byte[] bytes = text.replace("\r", "").getBytes(StandardCharsets.UTF_8);
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }
}

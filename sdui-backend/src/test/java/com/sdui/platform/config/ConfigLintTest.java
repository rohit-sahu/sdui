package com.sdui.platform.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.sdui.platform.json.Jn;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/** "Schema linting" for configuration: bad screen JSON fails the build, not production. */
class ConfigLintTest {

    private static final Set<String> TYPES = Set.of(
            "text", "email", "password", "phone", "number", "currency", "masked", "textarea", "otp",
            "dropdown", "multiselect", "radio", "checkbox", "checkboxGroup", "toggle", "slider",
            "date", "time", "datetime", "file", "hidden",
            "heading", "paragraph", "richText", "alert", "divider", "image", "summary",
            "section", "card", "grid", "tabs", "accordion", "repeater");

    private final PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();

    @Test
    void everyScreenIsWellFormed() throws Exception {
        List<Resource> screens = new ArrayList<>();
        screens.addAll(Arrays.asList(resolver.getResources("classpath*:shared/screens/*.json")));
        screens.addAll(Arrays.asList(resolver.getResources("classpath*:products/*/screens/*.json")));
        assertFalse(screens.isEmpty());

        for (Resource r : screens) {
            JsonNode screen;
            try (InputStream in = r.getInputStream()) {
                screen = Jn.MAPPER.readTree(in);
            }
            String file = r.getFilename().replace(".json", "");
            assertEquals(file, screen.path("screenId").asText(), "screenId must match file name: " + r.getFilename());
            assertTrue(screen.path("sections").isArray(), "sections must be an array: " + file);
            Set<String> ids = new HashSet<>();
            lint(screen.path("sections"), ids, file);
            for (JsonNode a : screen.path("actions")) {
                assertTrue(a.hasNonNull("id") && a.hasNonNull("type"), "action needs id and type: " + file);
            }
        }
    }

    /** B17: a formKey may be satisfied by a shared screen OR by a screen in any product folder. */
    @Test
    void everyBpmnFormKeyHasAScreen() throws Exception {
        Pattern formKey = Pattern.compile("flowable:formKey=\"([^\"]+)\"");
        for (Resource r : resolver.getResources("classpath*:processes/*.bpmn20.xml")) {
            String xml = new String(r.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            Matcher m = formKey.matcher(xml);
            while (m.find()) {
                String key = m.group(1);
                boolean shared = new ClassPathResource("shared/screens/" + key + ".json").exists();
                boolean inProduct = resolver.getResources("classpath*:products/*/screens/" + key + ".json").length > 0;
                assertTrue(shared || inProduct, "no shared or product screen for formKey " + key);
            }
        }
    }

    private void lint(JsonNode defs, Set<String> ids, String screen) {
        for (JsonNode d : defs) {
            String id = d.path("id").asText("");
            assertFalse(id.isEmpty(), "component without id in " + screen);
            assertTrue(ids.add(id), "duplicate component id '" + id + "' in " + screen);
            assertTrue(TYPES.contains(d.path("type").asText()), "unknown type '" + d.path("type").asText() + "' (" + id + ") in " + screen);
            lint(d.path("components"), ids, screen);
        }
    }
}

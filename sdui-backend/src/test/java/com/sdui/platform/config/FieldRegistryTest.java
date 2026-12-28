package com.sdui.platform.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sdui.platform.json.Jn;
import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/**
 * B16 (part): one bind path must not mean different kinds of value on different screens, and the shipped screens
 * are summarised in target/field-registry.json (path, type families, sensitive flag) as the start of a data dictionary.
 * Repeater item fields are written as "nominees[].name". Not covered: PII classification beyond "sensitive", a committed schema.
 */
class FieldRegistryTest {

    private static final Map<String, String> FAMILY = Map.ofEntries(
            Map.entry("text", "string"), Map.entry("email", "string"), Map.entry("password", "string"),
            Map.entry("phone", "string"), Map.entry("masked", "string"), Map.entry("textarea", "string"),
            Map.entry("otp", "string"), Map.entry("number", "number"), Map.entry("currency", "number"),
            Map.entry("slider", "number"), Map.entry("dropdown", "choice"), Map.entry("radio", "choice"),
            Map.entry("multiselect", "choices"), Map.entry("checkboxGroup", "choices"),
            Map.entry("checkbox", "boolean"), Map.entry("toggle", "boolean"),
            Map.entry("date", "date"), Map.entry("time", "time"), Map.entry("datetime", "datetime"), Map.entry("file", "file"));

    /** Types that never hold a user value even when they have a bind. */
    private static final Set<String> SKIP = Set.of("hidden", "summary", "heading", "paragraph", "richText", "alert", "divider", "image");

    private static final class Entry {
        final Set<String> families = new LinkedHashSet<>();
        final Set<String> where = new LinkedHashSet<>();
        boolean sensitive;
    }

    private final Map<String, Entry> byPath = new TreeMap<>();

    @Test
    void everyBindPathHasOneTypeFamilyAndTheInventoryIsWritten() throws Exception {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        List<Resource> screens = new ArrayList<>();
        screens.addAll(Arrays.asList(resolver.getResources("classpath*:shared/screens/*.json")));
        screens.addAll(Arrays.asList(resolver.getResources("classpath*:products/*/screens/*.json")));
        assertFalse(screens.isEmpty());

        for (Resource r : screens) {
            JsonNode screen;
            try (InputStream in = r.getInputStream()) {
                screen = Jn.MAPPER.readTree(in);
            }
            String label = r.getURL().toString().replaceAll("^.*/(shared|products)/", "$1/");
            walk(screen.path("sections"), "", label);
        }

        List<String> conflicts = new ArrayList<>();
        byPath.forEach((path, e) -> {
            if (e.families.size() > 1) {
                conflicts.add(path + " is " + e.families + " in " + e.where);
            }
        });

        ArrayNode out = Jn.MAPPER.createArrayNode();
        byPath.forEach((path, e) -> {
            ObjectNode o = out.addObject();
            o.put("path", path);
            ArrayNode f = o.putArray("types");
            e.families.forEach(f::add);
            o.put("sensitive", e.sensitive);
        });
        File dir = new File("target");
        if (dir.isDirectory()) {
            Jn.MAPPER.writerWithDefaultPrettyPrinter().writeValue(new File(dir, "field-registry.json"), out);
        }

        assertTrue(conflicts.isEmpty(), "Same bind path, different kinds of value: " + conflicts);
    }

    private void walk(JsonNode defs, String prefix, String label) {
        for (JsonNode d : defs) {
            String type = d.path("type").asText();
            String bind = d.path("bind").asText("");
            String path = bind.isEmpty() ? null : (prefix.isEmpty() ? bind : prefix + "." + bind);
            if (path != null && !SKIP.contains(type)) {
                Entry e = byPath.computeIfAbsent(path, k -> new Entry());
                e.families.add(FAMILY.getOrDefault(type, type));
                e.where.add(label + "#" + d.path("id").asText());
                e.sensitive |= d.path("sensitive").asBoolean(false);
            }
            String childPrefix = prefix;
            if (path != null && "repeater".equals(type)) {
                childPrefix = path + "[]";
            }
            walk(d.path("components"), childPrefix, label);
        }
    }
}

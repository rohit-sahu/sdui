package com.sdui.platform.validation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sdui.platform.json.Jn;
import com.sdui.platform.rules.Rules;
import com.sdui.platform.upload.UploadService;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Turns an untrusted submit into trusted candidate data:
 *  1. field whitelist: only visible, bound fields of THIS screen are accepted (prevents mass assignment);
 *  2. type sanity: scalars stay scalars, uploaded files must be ones this journey actually uploaded;
 *  3. clearWhenHidden fields are removed;
 *  4. computed fields are recalculated on the server (client values are ignored).
 */
@Component
public class ScreenSanitizer {

    private static final Logger log = LoggerFactory.getLogger(ScreenSanitizer.class);
    private static final int MAX_TEXT = 10_000;

    private final UploadService uploads;

    public ScreenSanitizer(UploadService uploads) {
        this.uploads = uploads;
    }

    public ObjectNode apply(JsonNode defs, JsonNode journeyData, JsonNode submitted, String journeyId) {
        ObjectNode candidate = journeyData != null && journeyData.isObject()
                ? ((ObjectNode) journeyData).deepCopy() : Jn.MAPPER.createObjectNode();
        JsonNode sub = submitted != null && submitted.isObject() ? submitted : Jn.MAPPER.createObjectNode();

        // Visibility is decided on stored data + submitted data; only the visible paths are then copied over.
        JsonNode probe = Jn.deepMerge(candidate, sub);
        ScreenWalker.walk(defs, probe, (def, path, data) -> {
            if (path == null) {
                return;
            }
            if ("repeater".equals(def.path("type").asText())) {
                Jn.set(candidate, path, Jn.MAPPER.createArrayNode());   // items are refilled by the child visits
                return;
            }
            JsonNode value = clean(def, Jn.get(sub, path), journeyId);
            if (value == null) {
                Jn.remove(candidate, path);
            } else {
                Jn.set(candidate, path, value);
            }
        });

        ScreenWalker.walk(defs, candidate, new ScreenWalker.Visitor() {
            @Override
            public void visit(JsonNode def, String path, Map<String, Object> data) {
                // nothing: only hidden components matter in this pass
            }

            @Override
            public void hidden(JsonNode def, String path) {
                if (path != null && def.path("clearWhenHidden").asBoolean(false)) {
                    Jn.remove(candidate, path);
                }
            }
        });

        for (int pass = 0; pass < 2; pass++) {   // two passes settle computed fields that depend on each other
            ScreenWalker.walk(defs, candidate, (def, path, data) -> {
                JsonNode expr = def.get("computed");
                if (path == null || expr == null) {
                    return;
                }
                try {
                    JsonNode value = Rules.toNode(Rules.eval(expr, data));
                    if (value != null) {
                        Jn.set(candidate, path, value);
                    }
                } catch (RuntimeException e) {
                    log.warn("Computed field '{}' could not be calculated: {}", path, e.getMessage());
                }
            });
        }
        return candidate;
    }

    private JsonNode clean(JsonNode def, JsonNode v, String journeyId) {
        if (v == null || v.isNull() || v.isMissingNode()) {
            return null;
        }
        switch (def.path("type").asText()) {
            case "file":
                return cleanFiles(v, journeyId);
            case "multiselect":
            case "checkboxGroup":
                if (!v.isArray() || v.size() > 200) {
                    return null;
                }
                for (JsonNode x : v) {
                    if (!safeScalar(x)) {
                        return null;
                    }
                }
                return v;
            default:
                return safeScalar(v) ? v : null;
        }
    }

    private static boolean safeScalar(JsonNode n) {
        return n.isValueNode() && !(n.isTextual() && n.asText().length() > MAX_TEXT);
    }

    /** Never trust file metadata from the client: replace it with what the upload service stored. */
    private JsonNode cleanFiles(JsonNode v, String journeyId) {
        if (uploads == null) {
            return null;
        }
        if (v.isObject()) {
            return uploads.find(journeyId, v.path("id").asText(""));
        }
        if (v.isArray() && v.size() <= 20) {
            ArrayNode out = Jn.MAPPER.createArrayNode();
            for (JsonNode f : v) {
                JsonNode meta = f.isObject() ? uploads.find(journeyId, f.path("id").asText("")) : null;
                if (meta != null) {
                    out.add(meta);
                }
            }
            return out.size() == 0 ? null : out;
        }
        return null;
    }
}

package com.sdui.platform.journey;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sdui.platform.api.ApiException;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * F1/I10: the client sends the component types it can render in X-SDUI-Capabilities.
 *
 * - No header: nothing changes (curl, tests, older clients).
 * - An unknown component that is optional is removed from the screen, together with its validations,
 *   so the server never asks for a value the user cannot enter.
 * - An unknown component that is REQUIRED (or contains one) cannot be removed without skipping required data.
 *   The server answers 426 CLIENT_UPDATE_REQUIRED, which the client shows as an error.
 *
 * Submit and draft use the same adapted screen as the client sees, so what is validated is what was shown.
 * Not covered: swapping in a fallback component, and negotiating attributes (only component types).
 */
@Component
public class ClientCapabilities {

    public static final String HEADER = "X-SDUI-Capabilities";

    private static final Logger log = LoggerFactory.getLogger(ClientCapabilities.class);
    private static final Pattern TOKEN = Pattern.compile("^[A-Za-z][A-Za-z0-9_-]{0,63}$");
    private static final int MAX_TOKENS = 200;

    /** Capabilities of the current request, or null when the client did not send the header. */
    public Set<String> current() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            return parse(attrs.getRequest().getHeader(HEADER));
        }
        return null;
    }

    static Set<String> parse(String header) {
        if (header == null || header.isBlank()) {
            return null;
        }
        Set<String> out = new HashSet<>();
        for (String raw : header.split(",")) {
            String t = raw.trim();
            if (TOKEN.matcher(t).matches()) {
                out.add(t);
            }
            if (out.size() >= MAX_TOKENS) {
                break;
            }
        }
        return out.isEmpty() ? null : out;
    }

    /** Adapts the screen to the current request. Returns the same instance when nothing needs to change. */
    public JsonNode adapt(JsonNode screen) {
        return adapt(screen, current());
    }

    public JsonNode adapt(JsonNode screen, Set<String> capabilities) {
        if (capabilities == null || !hasUnknown(screen.path("sections"), capabilities)) {
            return screen;
        }
        ObjectNode copy = screen.deepCopy();   // never modify the shared cached tree
        prune(copy.path("sections"), capabilities);
        return copy;
    }

    private static boolean hasUnknown(JsonNode defs, Set<String> caps) {
        for (JsonNode d : defs) {
            if (!caps.contains(d.path("type").asText()) || hasUnknown(d.path("components"), caps)) {
                return true;
            }
        }
        return false;
    }

    private static void prune(JsonNode defs, Set<String> caps) {
        if (!(defs instanceof ArrayNode arr)) {
            return;
        }
        Iterator<JsonNode> it = arr.iterator();
        while (it.hasNext()) {
            JsonNode d = it.next();
            String type = d.path("type").asText();
            if (caps.contains(type)) {
                prune(d.path("components"), caps);
                continue;
            }
            if (mustHave(d)) {
                throw new ApiException(HttpStatus.UPGRADE_REQUIRED, "CLIENT_UPDATE_REQUIRED",
                        "Your app version cannot show this step. Please update the app and try again.");
            }
            log.warn("Client cannot render component type '{}' (id '{}'). It is removed from the screen.",
                    type, d.path("id").asText("?"));
            it.remove();
        }
    }

    /** True when this component, or anything inside it, can make the form invalid when left empty. */
    private static boolean mustHave(JsonNode d) {
        if (d.path("required").asBoolean(false) || d.has("requiredWhen")) {
            return true;
        }
        for (JsonNode v : d.path("validations")) {
            if ("required".equals(v.path("rule").asText())) {
                return true;
            }
        }
        for (JsonNode child : d.path("components")) {
            if (mustHave(child)) {
                return true;
            }
        }
        return false;
    }
}

package com.sdui.platform.validation;

import com.fasterxml.jackson.databind.JsonNode;
import com.sdui.platform.rules.Rules;
import java.util.Map;

/** Server copy of packages/sdui-react/src/rules/state.ts */
public final class ComponentState {

    private ComponentState() {}

    public static boolean visible(JsonNode def, Map<String, Object> data) {
        return Rules.bool(def.get("visibleWhen"), data, !def.path("hidden").asBoolean(false));
    }

    public static boolean enabled(JsonNode def, Map<String, Object> data) {
        return Rules.bool(def.get("enabledWhen"), data, !def.path("disabled").asBoolean(false));
    }

    public static boolean required(JsonNode def, Map<String, Object> data) {
        boolean fallback = def.path("required").asBoolean(false) || hasRule(def, "required");
        return Rules.bool(def.get("requiredWhen"), data, fallback);
    }

    private static boolean hasRule(JsonNode def, String name) {
        for (JsonNode r : def.path("validations")) {
            if (name.equals(r.path("rule").asText())) {
                return true;
            }
        }
        return false;
    }
}

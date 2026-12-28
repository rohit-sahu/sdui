package com.sdui.platform.validation;

import com.fasterxml.jackson.databind.JsonNode;
import com.sdui.platform.json.Jn;
import java.util.HashMap;
import java.util.Map;

/** Server copy of walkVisible() in the frontend: visits only visible components; repeaters expand per item. */
public final class ScreenWalker {

    private static final int MAX_ITEMS = 200;

    private ScreenWalker() {}

    public interface Visitor {
        /** Called for every visible component. {@code path} is null when the component has no bind. */
        void visit(JsonNode def, String path, Map<String, Object> data);

        /** Called for a component that is hidden by its rules (its children are not visited). */
        default void hidden(JsonNode def, String path) {}
    }

    public static void walk(JsonNode defs, JsonNode values, Visitor visitor) {
        walk(defs, values, Jn.toPlainMap(values), "", null, visitor);
    }

    private static void walk(JsonNode defs, JsonNode values, Map<String, Object> base, String prefix,
                             Map<String, Object> scope, Visitor visitor) {
        if (defs == null || !defs.isArray()) {
            return;
        }
        for (JsonNode def : defs) {
            Map<String, Object> data = scope == null ? base : scope;
            String bind = text(def, "bind");
            String path = bind == null ? null : (prefix.isEmpty() ? bind : prefix + "." + bind);
            if (!ComponentState.visible(def, data)) {
                visitor.hidden(def, path);
                continue;
            }
            if (path != null) {
                visitor.visit(def, path, data);
            }
            JsonNode children = def.get("components");
            if ("repeater".equals(def.path("type").asText()) && path != null) {
                JsonNode items = Jn.get(values, path);
                if (items != null && items.isArray()) {
                    for (int i = 0; i < items.size() && i < MAX_ITEMS; i++) {
                        Map<String, Object> itemScope = new HashMap<>(base);
                        itemScope.put("$item", Jn.toPlain(items.get(i)));
                        itemScope.put("$index", (double) i);
                        walk(children, values, base, path + "." + i, itemScope, visitor);
                    }
                }
            } else {
                walk(children, values, base, prefix, scope, visitor);
            }
        }
    }

    private static String text(JsonNode def, String key) {
        JsonNode n = def.get(key);
        return n != null && n.isTextual() && !n.asText().isBlank() ? n.asText() : null;
    }
}

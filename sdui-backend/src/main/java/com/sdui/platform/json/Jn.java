package com.sdui.platform.json;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.NullNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Small path/merge helpers over Jackson trees. Paths look like "applicant.address.city" or "nominees.0.name". */
public final class Jn {

    public static final ObjectMapper MAPPER = new ObjectMapper();
    private static final int MAX_INDEX = 500;

    private Jn() {}

    public static String[] split(String path) {
        return Arrays.stream(path.replaceAll("\\[(\\d+)\\]", ".$1").split("\\."))
                .filter(s -> !s.isEmpty()).toArray(String[]::new);
    }

    public static boolean isIndex(String s) {
        return !s.isEmpty() && s.length() <= 4 && s.chars().allMatch(Character::isDigit);
    }

    private static JsonNode child(JsonNode n, String key) {
        if (n.isObject()) {
            return n.get(key);
        }
        if (n.isArray() && isIndex(key)) {
            return n.get(Integer.parseInt(key));
        }
        return null;
    }

    /** Returns null when the path is missing or the value is JSON null. */
    public static JsonNode get(JsonNode root, String path) {
        if (root == null || path == null || path.isBlank()) {
            return null;
        }
        JsonNode cur = root;
        for (String k : split(path)) {
            if (cur == null) {
                return null;
            }
            cur = child(cur, k);
        }
        return cur == null || cur.isNull() || cur.isMissingNode() ? null : cur;
    }

    public static void set(JsonNode root, String path, JsonNode value) {
        String[] keys = split(path);
        JsonNode cur = root;
        for (int i = 0; i < keys.length; i++) {
            String k = keys[i];
            boolean last = i == keys.length - 1;
            boolean nextIsIndex = !last && isIndex(keys[i + 1]);
            if (cur instanceof ObjectNode o) {
                if (last) {
                    o.set(k, value);
                    return;
                }
                JsonNode next = o.get(k);
                if (next == null || !(next.isObject() || next.isArray())) {
                    next = nextIsIndex ? o.putArray(k) : o.putObject(k);
                }
                cur = next;
            } else if (cur instanceof ArrayNode a && isIndex(k)) {
                int idx = Integer.parseInt(k);
                if (idx > MAX_INDEX) {
                    throw new IllegalArgumentException("Index too large: " + idx);
                }
                while (a.size() <= idx) {
                    a.addNull();
                }
                if (last) {
                    a.set(idx, value);
                    return;
                }
                JsonNode next = a.get(idx);
                if (next == null || !(next.isObject() || next.isArray())) {
                    next = nextIsIndex ? MAPPER.createArrayNode() : MAPPER.createObjectNode();
                    a.set(idx, next);
                }
                cur = next;
            } else {
                return;
            }
        }
    }

    public static void remove(JsonNode root, String path) {
        String[] keys = split(path);
        if (keys.length == 0) {
            return;
        }
        JsonNode parent = root;
        for (int i = 0; i < keys.length - 1 && parent != null; i++) {
            parent = child(parent, keys[i]);
        }
        if (parent == null) {
            return;
        }
        String last = keys[keys.length - 1];
        if (parent instanceof ObjectNode o) {
            o.remove(last);
        } else if (parent instanceof ArrayNode a && isIndex(last) && Integer.parseInt(last) < a.size()) {
            a.set(Integer.parseInt(last), NullNode.getInstance());
        }
    }

    /** Objects merge recursively; arrays and scalars in {@code overlay} replace the base. Inputs are not modified. */
    public static ObjectNode deepMerge(JsonNode base, JsonNode overlay) {
        ObjectNode out = base != null && base.isObject() ? ((ObjectNode) base).deepCopy() : MAPPER.createObjectNode();
        if (overlay != null && overlay.isObject()) {
            overlay.fields().forEachRemaining(e -> {
                JsonNode existing = out.get(e.getKey());
                JsonNode v = e.getValue();
                if (v.isObject() && existing != null && existing.isObject()) {
                    out.set(e.getKey(), deepMerge(existing, v));
                } else {
                    out.set(e.getKey(), v.deepCopy());
                }
            });
        }
        return out;
    }

    /** Same meaning as the frontend: null, "", false and [] are empty. */
    public static boolean isEmpty(JsonNode v) {
        return v == null || v.isNull() || v.isMissingNode()
                || (v.isTextual() && v.asText().isEmpty())
                || (v.isBoolean() && !v.booleanValue())
                || (v.isArray() && v.size() == 0);
    }

    /** Plain Java structure for the JsonLogic engine. Numbers become Double, like the engine's own parser. */
    public static Object toPlain(JsonNode n) {
        if (n == null || n.isNull() || n.isMissingNode()) {
            return null;
        }
        if (n.isNumber()) {
            return n.asDouble();
        }
        if (n.isBoolean()) {
            return n.booleanValue();
        }
        if (n.isTextual()) {
            return n.textValue();
        }
        if (n.isArray()) {
            List<Object> list = new ArrayList<>(n.size());
            n.forEach(x -> list.add(toPlain(x)));
            return list;
        }
        if (n.isObject()) {
            Map<String, Object> map = new LinkedHashMap<>();
            n.fields().forEachRemaining(e -> map.put(e.getKey(), toPlain(e.getValue())));
            return map;
        }
        return n.asText();
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> toPlainMap(JsonNode n) {
        Object o = toPlain(n);
        return o instanceof Map ? (Map<String, Object>) o : new LinkedHashMap<>();
    }
}

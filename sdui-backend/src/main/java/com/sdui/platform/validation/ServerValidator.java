package com.sdui.platform.validation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sdui.platform.api.Dto.FieldError;
import com.sdui.platform.json.Jn;
import com.sdui.platform.rules.Rules;
import io.github.jamsesso.jsonlogic.JsonLogic;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Levels 1-3 of the validation strategy, run again on the server for every submit:
 * field rules, cross-field JsonLogic rules, and async/remote validators.
 * It mirrors packages/sdui-react/src/validation/index.ts rule by rule.
 *
 * R4: email and phone components get a default format check when the screen has no explicit rule.
 * R9: date, time and datetime values must parse, and minDate/maxDate compare real dates, not text.
 * Not covered yet: a configured time zone for "today" (the server default zone is used).
 */
@Component
public class ServerValidator {

    private static final Logger log = LoggerFactory.getLogger(ServerValidator.class);
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$");
    private static final String DEFAULT_PHONE = "^\\+?[0-9]{7,15}$";
    private static final Set<String> NUMERIC_TYPES = Set.of("number", "currency", "slider");
    private static final Set<String> OPTION_TYPES = Set.of("dropdown", "radio", "multiselect", "checkboxGroup");
    private static final Set<String> TEMPORAL_TYPES = Set.of("date", "time", "datetime");

    private static final ObjectNode DEFAULT_REQUIRED = message("validation.required", "This field is required");
    private static final ObjectNode DEFAULT_INVALID = message("validation.invalid", "This value is not valid");
    private static final ObjectNode INVALID_NUMBER = message("validation.number", "Enter a valid number");
    private static final ObjectNode INVALID_OPTION = message("validation.option", "Select one of the available options");
    private static final ObjectNode INVALID_DATE = message("validation.datetime", "Enter a valid date or time");
    private static final ObjectNode INVALID_EMAIL = message("validation.email", "Enter a valid email address");
    private static final ObjectNode INVALID_PHONE = message("validation.phone", "Enter a valid phone number");

    private final Map<String, AsyncValidator> asyncValidators;

    public ServerValidator(Map<String, AsyncValidator> asyncValidators) {
        this.asyncValidators = asyncValidators;
    }

    private static ObjectNode message(String key, String def) {
        return Jn.MAPPER.createObjectNode().put("key", key).put("default", def);
    }

    /** Returns one error per field (the first failing rule), in screen order. Empty list = valid. */
    public List<FieldError> validate(JsonNode defs, JsonNode values) {
        List<FieldError> errors = new ArrayList<>();
        ScreenWalker.walk(defs, values, (def, path, data) -> {
            if (path == null || !ComponentState.enabled(def, data)) {
                return;
            }
            JsonNode value = Jn.get(values, path);
            JsonNode err = fieldError(def, value, data, values);
            if (err == null) {
                err = remoteError(def, value);
            }
            if (err != null) {
                errors.add(new FieldError(path, err));
            }
        });
        return errors;
    }

    private JsonNode fieldError(JsonNode def, JsonNode value, Map<String, Object> data, JsonNode values) {
        List<JsonNode> rules = effectiveRules(def);
        boolean empty = Jn.isEmpty(value);
        if (ComponentState.required(def, data) && empty) {
            for (JsonNode r : rules) {
                if ("required".equals(r.path("rule").asText()) && r.has("message")) {
                    return r.get("message");
                }
            }
            return DEFAULT_REQUIRED;
        }
        if (!empty) {
            JsonNode typeErr = typeError(def, value);
            if (typeErr != null) {
                return typeErr;
            }
        }
        for (JsonNode r : rules) {
            String name = r.path("rule").asText();
            if ("required".equals(name) || "async".equals(name)) {
                continue;
            }
            JsonNode when = r.get("when");
            if (when != null && !Rules.bool(when, data, true)) {
                continue;
            }
            if (!check(name, r, value, empty, data, values)) {
                return r.has("message") ? r.get("message") : DEFAULT_INVALID;
            }
        }
        return null;
    }

    /** R4: the rules written on the screen, plus default format checks for email and phone components. */
    private static List<JsonNode> effectiveRules(JsonNode def) {
        List<JsonNode> out = new ArrayList<>();
        def.path("validations").forEach(out::add);
        String type = def.path("type").asText();
        if ("email".equals(type) && !hasRule(out, "email")) {
            out.add(implicit("email", INVALID_EMAIL));
        }
        if ("phone".equals(type) && !hasRule(out, "phone") && !hasRule(out, "pattern")) {
            out.add(implicit("phone", INVALID_PHONE));
        }
        return out;
    }

    private static boolean hasRule(List<JsonNode> rules, String name) {
        for (JsonNode r : rules) {
            if (name.equals(r.path("rule").asText())) {
                return true;
            }
        }
        return false;
    }

    private static JsonNode implicit(String rule, ObjectNode message) {
        ObjectNode r = Jn.MAPPER.createObjectNode();
        r.put("rule", rule);
        r.set("message", message);
        return r;
    }

    /** Value must be numeric for numeric components, a real date or time for temporal ones, and one of the static options for choice components. */
    private JsonNode typeError(JsonNode def, JsonNode v) {
        String type = def.path("type").asText();
        if (NUMERIC_TYPES.contains(type) && Double.isNaN(num(v))) {
            return INVALID_NUMBER;
        }
        if (TEMPORAL_TYPES.contains(type) && !validTemporal(type, v)) {
            return INVALID_DATE;
        }
        JsonNode ds = def.path("dataSource");
        if (OPTION_TYPES.contains(type) && "static".equals(ds.path("type").asText())) {
            Set<String> allowed = new HashSet<>();
            for (JsonNode o : ds.path("options")) {
                allowed.add(o.path("value").asText());
            }
            if (v.isArray()) {
                for (JsonNode x : v) {
                    if (!allowed.contains(x.asText())) {
                        return INVALID_OPTION;
                    }
                }
            } else if (!allowed.contains(v.asText())) {
                return INVALID_OPTION;
            }
        }
        return null;
    }

    /** R9: date is yyyy-MM-dd, time is HH:mm[:ss], datetime is yyyy-MM-ddTHH:mm[:ss] (what the browser inputs produce). */
    private static boolean validTemporal(String type, JsonNode v) {
        if (!v.isTextual()) {
            return false;
        }
        String s = v.asText();
        try {
            if ("date".equals(type)) {
                if (s.length() != 10) {
                    return false;
                }
                LocalDate.parse(s);
            } else if ("time".equals(type)) {
                LocalTime.parse(s);
            } else {
                LocalDateTime.parse(s);
            }
            return true;
        } catch (DateTimeParseException e) {
            return false;
        }
    }

    private boolean check(String name, JsonNode rule, JsonNode v, boolean empty, Map<String, Object> data, JsonNode values) {
        final JsonNode rv = rule.get("value");
        return switch (name) {
            case "minLength" -> empty || text(v).length() >= num(rv);
            case "maxLength" -> empty || text(v).length() <= num(rv);
            case "min" -> empty || num(v) >= num(rv);
            case "max" -> empty || num(v) <= num(rv);
            case "pattern" -> empty || find(rv == null ? null : rv.asText(), text(v));
            case "email" -> empty || EMAIL.matcher(text(v)).matches();
            case "phone" -> empty || find(rv != null && rv.isTextual() ? rv.asText() : DEFAULT_PHONE, text(v));
            case "minDate" -> empty || dateLimit(v, rv, true);
            case "maxDate" -> empty || dateLimit(v, rv, false);
            case "minItems" -> size(v) >= num(rv);
            case "maxItems" -> size(v) <= num(rv);
            case "fileType" -> files(v).stream().allMatch(f -> matchesAccept(f, rv == null ? "" : rv.asText()));
            case "fileSize" -> files(v).stream().allMatch(f -> f.path("size").asDouble() <= num(rv) * 1024 * 1024);
            case "equalsField" -> Objects.equals(Jn.toPlain(v), Jn.toPlain(Jn.get(values, rule.path("field").asText())));
            case "custom" -> custom(rule, data);
            default -> unknownRule(name);
        };
    }

    /** R9: compares real dates. A malformed value or a missing/invalid limit is invalid (fail closed). */
    private static boolean dateLimit(JsonNode v, JsonNode limit, boolean isMin) {
        LocalDate value = parseDate(text(v));
        LocalDate bound = parseDate(Rules.resolveDate(limit == null || limit.isNull() ? null : limit.asText()));
        if (value == null) {
            return false;
        }
        if (bound == null) {
            log.warn("minDate/maxDate rule has a missing or invalid limit '{}'. The field is rejected. Fix the screen configuration.", limit);
            return false;
        }
        return isMin ? !value.isBefore(bound) : !value.isAfter(bound);
    }

    /** Takes the date part (first 10 characters), so datetime values work too. Null when it is not a real date. */
    private static LocalDate parseDate(String s) {
        if (s == null || s.length() < 10) {
            return null;
        }
        try {
            return LocalDate.parse(s.substring(0, 10));
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /** R2: an unknown rule name is a configuration error. Fail closed instead of silently passing. */
    private static boolean unknownRule(String name) {
        log.error("Unknown validation rule '{}'. The field is rejected. Fix the screen configuration.", name);
        return false;
    }

    /** A custom rule that cannot be evaluated counts as INVALID (fail closed on the server). */
    private boolean custom(JsonNode rule, Map<String, Object> data) {
        JsonNode expr = rule.get("expr");
        if (expr == null) {
            return true;
        }
        try {
            Object r = Rules.eval(expr, data);
            return r == null || JsonLogic.truthy(r);
        } catch (RuntimeException e) {
            log.warn("Custom validation rule failed and was treated as invalid: {}", e.getMessage());
            return false;
        }
    }

    private JsonNode remoteError(JsonNode def, JsonNode value) {
        if (Jn.isEmpty(value)) {
            return null;
        }
        for (JsonNode r : def.path("validations")) {
            if (!"async".equals(r.path("rule").asText())) {
                continue;
            }
            String ref = r.path("ref").asText("");
            AsyncValidator validator = asyncValidators.get(ref);
            boolean ok;
            if (validator == null) {
                log.warn("No AsyncValidator bean named '{}'; the field is rejected", ref);
                ok = false;
            } else {
                try {
                    ok = validator.isValid(value);
                } catch (RuntimeException e) {
                    log.warn("AsyncValidator '{}' failed: {}", ref, e.getMessage());
                    ok = false;
                }
            }
            if (!ok) {
                return r.has("message") ? r.get("message") : DEFAULT_INVALID;
            }
        }
        return null;
    }

    private static boolean find(String regex, String text) {
        if (regex == null) {
            return false;
        }
        try {
            return Pattern.compile(regex).matcher(text).find();
        } catch (PatternSyntaxException e) {
            log.warn("Invalid regex in screen config: {}", regex);
            return false;
        }
    }

    private static String text(JsonNode v) {
        return v == null ? "" : v.asText();
    }

    private static double num(JsonNode v) {
        if (v == null) {
            return Double.NaN;
        }
        if (v.isNumber()) {
            return v.doubleValue();
        }
        if (v.isTextual()) {
            try {
                return Double.parseDouble(v.asText().trim());
            } catch (NumberFormatException e) {
                return Double.NaN;
            }
        }
        return Double.NaN;
    }

    private static int size(JsonNode v) {
        return v != null && v.isArray() ? v.size() : 0;
    }

    private static List<JsonNode> files(JsonNode v) {
        List<JsonNode> out = new ArrayList<>();
        if (v != null && v.isArray()) {
            v.forEach(x -> {
                if (x.isObject()) {
                    out.add(x);
                }
            });
        } else if (v != null && v.isObject()) {
            out.add(v);
        }
        return out;
    }

    static boolean matchesAccept(JsonNode file, String accept) {
        String name = file.path("name").asText("").toLowerCase(Locale.ROOT);
        String type = file.path("type").asText("").toLowerCase(Locale.ROOT);
        for (String raw : accept.split(",")) {
            String a = raw.trim().toLowerCase(Locale.ROOT);
            if (a.isEmpty()) {
                continue;
            }
            boolean ok = a.startsWith(".") ? name.endsWith(a)
                    : a.endsWith("/*") ? type.startsWith(a.substring(0, a.length() - 1))
                    : type.equals(a);
            if (ok) {
                return true;
            }
        }
        return false;
    }
}

package com.sdui.platform.validation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sdui.platform.api.ApiException;
import com.sdui.platform.api.Dto.FieldError;
import com.sdui.platform.data.DataSourceService;
import com.sdui.platform.json.Jn;
import com.sdui.platform.rules.Rules;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * R5: a choice component fed by an API data source is checked against what that source returns NOW, using the submitted
 * parameters (for example the state must belong to the submitted country). An empty parent value means no option is valid,
 * the same as the client. Options taken from a data path ("type": "data") are not checked yet.
 */
@Component
public class DynamicOptionValidator {

    private static final Logger log = LoggerFactory.getLogger(DynamicOptionValidator.class);
    private static final Set<String> OPTION_TYPES = Set.of("dropdown", "radio", "multiselect", "checkboxGroup");
    private static final ObjectNode INVALID_OPTION = Jn.MAPPER.createObjectNode()
            .put("key", "validation.option").put("default", "Select one of the available options");

    private final DataSourceService dataSources;

    public DynamicOptionValidator(DataSourceService dataSources) {
        this.dataSources = dataSources;
    }

    /** Returns one error per failing field. Paths in skipPaths already have an error and are not checked again. */
    public List<FieldError> check(JsonNode defs, JsonNode values, Set<String> skipPaths) {
        List<FieldError> errors = new ArrayList<>();
        ScreenWalker.walk(defs, values, (def, path, data) -> {
            if (path == null || skipPaths.contains(path)) {
                return;
            }
            JsonNode ds = def.path("dataSource");
            if (!OPTION_TYPES.contains(def.path("type").asText()) || !"api".equals(ds.path("type").asText())) {
                return;
            }
            if (!ComponentState.enabled(def, data)) {
                return;
            }
            JsonNode value = Jn.get(values, path);
            if (Jn.isEmpty(value)) {
                return;
            }
            Set<String> allowed = allowedValues(ds, data);
            boolean ok = true;
            if (value.isArray()) {
                for (JsonNode x : value) {
                    ok &= allowed.contains(x.asText());
                }
            } else {
                ok = allowed.contains(value.asText());
            }
            if (!ok) {
                errors.add(new FieldError(path, INVALID_OPTION));
            }
        });
        return errors;
    }

    private Set<String> allowedValues(JsonNode ds, Map<String, Object> data) {
        Set<String> out = new HashSet<>();
        Map<String, String> params = new HashMap<>();
        for (Map.Entry<String, JsonNode> p : ds.path("params").properties()) {
            JsonNode expr = p.getValue();
            JsonNode resolved;
            try {
                resolved = expr.isObject() ? Rules.toNode(Rules.eval(expr, data)) : expr;
            } catch (RuntimeException e) {
                log.warn("Data source parameter '{}' could not be evaluated: {}", p.getKey(), e.getMessage());
                return out;
            }
            if (resolved == null || Jn.isEmpty(resolved)) {
                return out;   // parent not chosen: the list is empty, so no value is valid
            }
            params.put(p.getKey(), resolved.asText());
        }
        String valueField = ds.path("valueField").asText("value");
        try {
            for (JsonNode option : dataSources.options(ds.path("ref").asText(null), params)) {
                out.add(option.path(valueField).asText());
            }
        } catch (ApiException e) {
            log.warn("Data source '{}' could not be read: {}", ds.path("ref").asText(""), e.getMessage());
        }
        return out;
    }
}

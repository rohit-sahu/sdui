package com.sdui.platform.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.sdui.platform.json.Jn;
import com.sdui.platform.rules.Rules;
import java.util.HashMap;
import java.util.Map;

/** A product is configuration: which BPMN process it runs and which values feed the routing decisions. */
public record ProductDef(String code, String name, String processKey, JsonNode routingVariables) {

    /** Evaluates the product's routing expressions into small Flowable variables (numbers become Integer when whole). */
    public Map<String, Object> routing(JsonNode data) {
        Map<String, Object> out = new HashMap<>();
        if (routingVariables == null || !routingVariables.isObject()) {
            return out;
        }
        Map<String, Object> plain = Jn.toPlainMap(data);
        routingVariables.fields().forEachRemaining(e -> {
            Object r = Rules.eval(e.getValue(), plain);
            if (r instanceof Number n) {
                double d = n.doubleValue();
                if (d == Math.rint(d) && Math.abs(d) < Integer.MAX_VALUE) {
                    out.put(e.getKey(), Integer.valueOf((int) d));
                } else {
                    out.put(e.getKey(), Double.valueOf(d));
                }
            } else if (r != null) {
                out.put(e.getKey(), r);
            }
        });
        return out;
    }
}

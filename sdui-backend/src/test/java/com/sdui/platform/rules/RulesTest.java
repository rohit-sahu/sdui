package com.sdui.platform.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.sdui.platform.json.Jn;
import org.junit.jupiter.api.Test;

class RulesTest {

    @Test
    void sharedVectorsGiveTheExpectedResults() throws Exception {
        JsonNode vectors = Jn.MAPPER.readTree(getClass().getResourceAsStream("/rule-vectors.json"));
        for (JsonNode v : vectors) {
            String name = v.get("name").asText();
            Object actual = Rules.eval(v.get("rule"), Jn.toPlainMap(v.get("data")));
            JsonNode expected = v.get("expected");
            if (expected.isNumber()) {
                assertEquals(expected.asDouble(), ((Number) actual).doubleValue(), 1e-9, name);
            } else {
                assertEquals(expected.booleanValue(), actual, name);
            }
        }
    }

    @Test
    void emiForTypicalLoanIsInExpectedRange() {
        double emi = ((Number) Rules.eval(Jn.MAPPER.valueToTree(java.util.Map.of("emi", java.util.List.of(200000, 12.5, 36))),
                java.util.Map.of())).doubleValue();
        assertTrue(emi > 6600 && emi < 6800, "emi was " + emi);
    }

    @Test
    void ageFromCalculatesYears() {
        double age = ((Number) Rules.eval(Jn.MAPPER.valueToTree(java.util.Map.of("ageFrom", java.util.List.of("1990-01-01"))),
                java.util.Map.of())).doubleValue();
        assertTrue(age >= 30);
    }

    @Test
    void relativeDatesResolve() {
        assertEquals(java.time.LocalDate.now().toString(), Rules.resolveDate("today"));
        assertEquals(java.time.LocalDate.now().minusYears(18).toString(), Rules.resolveDate("today-18y"));
        assertEquals("2020-01-01", Rules.resolveDate("2020-01-01"));
    }

    @Test
    void missingRuleUsesFallback() {
        assertTrue(Rules.bool(null, java.util.Map.of(), true));
    }
}

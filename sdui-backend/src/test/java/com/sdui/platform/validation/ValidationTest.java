package com.sdui.platform.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.sdui.platform.api.Dto.FieldError;
import com.sdui.platform.json.Jn;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Mirrors packages/sdui-react/src/validation/validation.test.ts so both sides agree. */
class ValidationTest {

    private static final String DEFS = """
            [
              { "id": "emp", "type": "radio", "bind": "a.emp", "required": true },
              { "id": "company", "type": "text", "bind": "a.company", "required": true, "clearWhenHidden": true,
                "visibleWhen": { "==": [ { "var": "a.emp" }, "SALARIED" ] } },
              { "id": "nominees", "type": "repeater", "bind": "nominees",
                "validations": [ { "rule": "minItems", "value": 1, "message": "min1" } ],
                "components": [ { "id": "n", "type": "text", "bind": "name", "required": true } ] }
            ]
            """;

    private final ServerValidator validator = new ServerValidator(Map.of());
    private final ScreenSanitizer sanitizer = new ScreenSanitizer(null);

    private static JsonNode json(String s) throws Exception {
        return Jn.MAPPER.readTree(s);
    }

    private static boolean hasError(List<FieldError> errors, String path) {
        return errors.stream().anyMatch(e -> e.path().equals(path));
    }

    @Test
    void skipsHiddenFieldsAndValidatesRepeaterItems() throws Exception {
        List<FieldError> errors = validator.validate(json(DEFS), json("{\"a\":{\"emp\":\"SELF\"},\"nominees\":[{}]}"));
        assertFalse(hasError(errors, "a.company"));
        assertTrue(hasError(errors, "nominees.0.name"));
    }

    @Test
    void requiresAConditionallyVisibleField() throws Exception {
        List<FieldError> errors = validator.validate(json(DEFS),
                json("{\"a\":{\"emp\":\"SALARIED\"},\"nominees\":[{\"name\":\"X\"}]}"));
        assertTrue(hasError(errors, "a.company"));
    }

    @Test
    void whitelistKeepsOnlyVisibleBoundFields() throws Exception {
        JsonNode result = sanitizer.apply(json(DEFS), json("{}"),
                json("{\"a\":{\"emp\":\"SELF\",\"company\":\"stale\"},\"nominees\":[{\"name\":\"X\"}],\"hack\":1}"), "j");
        assertEquals(json("{\"a\":{\"emp\":\"SELF\"},\"nominees\":[{\"name\":\"X\"}]}"), result);
    }

    @Test
    void clearWhenHiddenRemovesTheStoredValue() throws Exception {
        JsonNode result = sanitizer.apply(json(DEFS), json("{\"a\":{\"emp\":\"SALARIED\",\"company\":\"Old\"}}"),
                json("{\"a\":{\"emp\":\"SELF\"},\"nominees\":[{\"name\":\"X\"}]}"), "j");
        assertTrue(result.at("/a/company").isMissingNode());
    }

    @Test
    void clearedOptionalFieldIsRemovedFromStoredData() throws Exception {
        JsonNode defs = json("[ { \"id\": \"note\", \"type\": \"text\", \"bind\": \"note\" } ]");
        JsonNode result = sanitizer.apply(defs, json("{\"note\":\"old\"}"), json("{}"), "j");
        assertTrue(result.at("/note").isMissingNode());
    }

    @Test
    void computedFieldsAreRecalculatedOnTheServer() throws Exception {
        JsonNode defs = json("""
                [ { "id": "amt", "type": "number", "bind": "loan.amount" },
                  { "id": "emi", "type": "hidden", "bind": "loan.emi",
                    "computed": { "emi": [ { "var": "loan.amount" }, 0, 12 ] } } ]
                """);
        JsonNode result = sanitizer.apply(defs, json("{}"), json("{\"loan\":{\"amount\":120000,\"emi\":1}}"), "j");
        assertEquals(10000, result.at("/loan/emi").asLong());
    }

    @Test
    void numericAndOptionTypesAreChecked() throws Exception {
        JsonNode defs = json("""
                [ { "id": "amt", "type": "number", "bind": "amt" },
                  { "id": "tenure", "type": "dropdown", "bind": "tenure",
                    "dataSource": { "type": "static", "options": [ { "value": 12, "label": "12" }, { "value": 36, "label": "36" } ] } } ]
                """);
        List<FieldError> errors = validator.validate(defs, json("{\"amt\":\"abc\",\"tenure\":99}"));
        assertTrue(hasError(errors, "amt"));
        assertTrue(hasError(errors, "tenure"));
        assertTrue(validator.validate(defs, json("{\"amt\":5,\"tenure\":36}")).isEmpty());
    }

    @Test
    void unknownAsyncValidatorRejectsTheValue() throws Exception {
        JsonNode defs = json("[ { \"id\": \"pan\", \"type\": \"text\", \"bind\": \"pan\", \"validations\": [ { \"rule\": \"async\", \"ref\": \"nope\", \"message\": \"bad\" } ] } ]");
        assertTrue(hasError(validator.validate(defs, json("{\"pan\":\"X\"}")), "pan"));
    }

    @Test
    void panVerifierChecksTheFormat() throws Exception {
        PanVerifier pan = new PanVerifier();
        assertTrue(pan.isValid(json("\"ABCDE1234F\"")));
        assertFalse(pan.isValid(json("\"12345\"")));
    }
}

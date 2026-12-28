package com.sdui.platform.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.fasterxml.jackson.databind.JsonNode;
import com.sdui.platform.api.Dto.FieldError;
import com.sdui.platform.json.Jn;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** R2: a typo in a rule name must not pass silently. */
class UnknownRuleTest {

    private final ServerValidator validator = new ServerValidator(Map.of());

    @Test
    void unknownRuleNameFailsClosed() throws Exception {
        JsonNode defs = Jn.MAPPER.readTree(
                "[{\"id\":\"n\",\"type\":\"text\",\"bind\":\"n\",\"validations\":[{\"rule\":\"minLenght\",\"value\":3}]}]");
        JsonNode values = Jn.MAPPER.readTree("{\"n\":\"abcdef\"}");
        List<FieldError> errors = validator.validate(defs, values);
        assertEquals(1, errors.size());
    }

    @Test
    void knownRuleStillPasses() throws Exception {
        JsonNode defs = Jn.MAPPER.readTree(
                "[{\"id\":\"n\",\"type\":\"text\",\"bind\":\"n\",\"validations\":[{\"rule\":\"minLength\",\"value\":3}]}]");
        JsonNode values = Jn.MAPPER.readTree("{\"n\":\"abcdef\"}");
        assertEquals(0, validator.validate(defs, values).size());
    }
}

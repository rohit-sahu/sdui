package com.sdui.platform.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.fasterxml.jackson.databind.JsonNode;
import com.sdui.platform.json.Jn;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

/** R5: API-fed options are checked on the server, using the submitted parent value. Relies on datasources/states.json (IN has KA). */
@SpringBootTest
@TestPropertySource(properties = {"sdui.uploads.dir=target/test-uploads", "sdui.config.cache-enabled=false"})
class DynamicOptionValidatorTest {

    @Autowired DynamicOptionValidator checker;

    private static final String DEFS = """
            [{"id":"country","type":"dropdown","bind":"a.country",
               "dataSource":{"type":"static","options":[{"value":"IN","label":"India"},{"value":"US","label":"USA"}]}},
             {"id":"state","type":"dropdown","bind":"a.state","dependsOn":["a.country"],
               "dataSource":{"type":"api","ref":"states","params":{"country":{"var":"a.country"}}}}]""";

    private int errors(String values) throws Exception {
        JsonNode defs = Jn.MAPPER.readTree(DEFS);
        JsonNode v = Jn.MAPPER.readTree(values);
        return checker.check(defs, v, Set.of()).size();
    }

    @Test
    void aStateOfTheSubmittedCountryIsAccepted() throws Exception {
        assertEquals(0, errors("{\"a\":{\"country\":\"IN\",\"state\":\"KA\"}}"));
    }

    @Test
    void aStateThatDoesNotExistIsRejected() throws Exception {
        assertEquals(1, errors("{\"a\":{\"country\":\"IN\",\"state\":\"ZZ\"}}"));
    }

    @Test
    void aStateOfAnotherCountryIsRejected() throws Exception {
        assertEquals(1, errors("{\"a\":{\"country\":\"US\",\"state\":\"KA\"}}"));
    }

    @Test
    void aStateWithoutACountryIsRejected() throws Exception {
        assertEquals(1, errors("{\"a\":{\"state\":\"KA\"}}"));
    }

    @Test
    void anEmptyValueIsLeftToTheRequiredRule() throws Exception {
        assertEquals(0, errors("{\"a\":{\"country\":\"IN\"}}"));
    }

    @Test
    void pathsThatAlreadyHaveAnErrorAreSkipped() throws Exception {
        JsonNode defs = Jn.MAPPER.readTree(DEFS);
        JsonNode v = Jn.MAPPER.readTree("{\"a\":{\"country\":\"IN\",\"state\":\"ZZ\"}}");
        assertEquals(0, checker.check(defs, v, Set.of("a.state")).size());
    }
}

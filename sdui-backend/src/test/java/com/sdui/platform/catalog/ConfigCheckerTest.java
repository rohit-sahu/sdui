package com.sdui.platform.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.sdui.platform.json.Jn;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

/** B6/B17: the shipped config is clean, and the checker really catches the mistakes it claims to catch. */
@SpringBootTest
@TestPropertySource(properties = {"sdui.uploads.dir=target/test-uploads", "sdui.config.cache-enabled=false"})
class ConfigCheckerTest {

    @Autowired ConfigChecker checker;

    @Test
    void shippedConfigurationHasNoProblems() {
        assertEquals(List.of(), checker.check());
    }

    @Test
    void unknownProcessKeyIsReported() {
        List<String> problems = checker.checkProduct(new ProductDef("BAD_PRODUCT", "Bad", "noSuchProcess", null));
        assertFalse(problems.isEmpty());
        assertTrue(problems.get(0).contains("noSuchProcess"));
    }

    @Test
    void unknownRuleNameIsReported() throws Exception {
        JsonNode screen = Jn.MAPPER.readTree("""
                {"screenId":"t","sections":[{"id":"n","type":"text","bind":"n",
                  "validations":[{"rule":"minLenght","value":3}]}],"actions":[]}""");
        List<String> problems = checker.checkScreen("test", screen);
        assertEquals(1, problems.size());
        assertTrue(problems.get(0).contains("minLenght"));
    }

    @Test
    void unknownAsyncValidatorIsReported() throws Exception {
        JsonNode screen = Jn.MAPPER.readTree("""
                {"screenId":"t","sections":[{"id":"n","type":"text","bind":"n",
                  "validations":[{"rule":"async","ref":"no-such-bean"}]}],"actions":[]}""");
        assertEquals(1, checker.checkScreen("test", screen).size());
    }

    @Test
    void unknownDataSourceIsReported() throws Exception {
        JsonNode screen = Jn.MAPPER.readTree("""
                {"screenId":"t","sections":[{"id":"s","type":"dropdown","bind":"s",
                  "dataSource":{"type":"api","ref":"no-such-source"}}],"actions":[]}""");
        assertEquals(1, checker.checkScreen("test", screen).size());
    }

    @Test
    void duplicateActionIdIsReported() throws Exception {
        JsonNode screen = Jn.MAPPER.readTree("""
                {"screenId":"t","sections":[],
                 "actions":[{"id":"next","type":"SUBMIT"},{"id":"next","type":"BACK"}]}""");
        assertEquals(1, checker.checkScreen("test", screen).size());
    }
}

package com.sdui.platform.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.fasterxml.jackson.databind.JsonNode;
import com.sdui.platform.json.Jn;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** R4 and R9 on the server: default email/phone checks, date format, date comparison. */
class DateAndFormatValidationTest {

    private final ServerValidator validator = new ServerValidator(Map.of());

    private int errors(String defs, String values) throws Exception {
        JsonNode d = Jn.MAPPER.readTree(defs);
        JsonNode v = Jn.MAPPER.readTree(values);
        return validator.validate(d, v).size();
    }

    @Test
    void malformedDatesAreRejected() throws Exception {
        String defs = "[{\"id\":\"d\",\"type\":\"date\",\"bind\":\"d\"}]";
        assertEquals(1, errors(defs, "{\"d\":\"2024-13-45\"}"));
        assertEquals(1, errors(defs, "{\"d\":\"2023-02-29\"}"));
        assertEquals(1, errors(defs, "{\"d\":\"not a date\"}"));
        assertEquals(0, errors(defs, "{\"d\":\"1990-05-10\"}"));
    }

    @Test
    void timeAndDatetimeAreChecked() throws Exception {
        assertEquals(1, errors("[{\"id\":\"t\",\"type\":\"time\",\"bind\":\"t\"}]", "{\"t\":\"25:99\"}"));
        assertEquals(0, errors("[{\"id\":\"t\",\"type\":\"time\",\"bind\":\"t\"}]", "{\"t\":\"10:30\"}"));
        assertEquals(1, errors("[{\"id\":\"t\",\"type\":\"datetime\",\"bind\":\"t\"}]", "{\"t\":\"2024-05-10\"}"));
        assertEquals(0, errors("[{\"id\":\"t\",\"type\":\"datetime\",\"bind\":\"t\"}]", "{\"t\":\"2024-05-10T10:30\"}"));
    }

    @Test
    void minAndMaxDateCompareRealDates() throws Exception {
        String defs = """
                [{"id":"d","type":"date","bind":"d","validations":[
                  {"rule":"minDate","value":"2010-01-01","message":"too early"},
                  {"rule":"maxDate","value":"2020-12-31","message":"too late"}]}]""";
        assertEquals(1, errors(defs, "{\"d\":\"2009-12-31\"}"));
        assertEquals(1, errors(defs, "{\"d\":\"2021-01-01\"}"));
        assertEquals(0, errors(defs, "{\"d\":\"2010-01-01\"}"));
        assertEquals(0, errors(defs, "{\"d\":\"2020-12-31\"}"));
    }

    @Test
    void relativeLimitsStillWork() throws Exception {
        String defs = "[{\"id\":\"d\",\"type\":\"date\",\"bind\":\"d\",\"validations\":[{\"rule\":\"maxDate\",\"value\":\"today-18y\"}]}]";
        assertEquals(0, errors(defs, "{\"d\":\"1990-05-10\"}"));
        assertEquals(1, errors(defs, "{\"d\":\"2999-01-01\"}"));
    }

    @Test
    void aDateRuleWithoutALimitFailsClosed() throws Exception {
        String defs = "[{\"id\":\"d\",\"type\":\"date\",\"bind\":\"d\",\"validations\":[{\"rule\":\"minDate\"}]}]";
        assertEquals(1, errors(defs, "{\"d\":\"2024-05-10\"}"));
    }

    @Test
    void emailComponentIsCheckedWithoutAnExplicitRule() throws Exception {
        String defs = "[{\"id\":\"e\",\"type\":\"email\",\"bind\":\"e\"}]";
        assertEquals(1, errors(defs, "{\"e\":\"nope\"}"));
        assertEquals(0, errors(defs, "{\"e\":\"a@b.co\"}"));
        assertEquals(0, errors(defs, "{}"));
    }

    @Test
    void phoneComponentIsCheckedWithoutAnExplicitRule() throws Exception {
        String defs = "[{\"id\":\"p\",\"type\":\"phone\",\"bind\":\"p\"}]";
        assertEquals(1, errors(defs, "{\"p\":\"abc\"}"));
        assertEquals(0, errors(defs, "{\"p\":\"+919876543210\"}"));
    }

    @Test
    void anExplicitPhoneRuleReplacesTheDefault() throws Exception {
        String defs = """
                [{"id":"p","type":"phone","bind":"p","validations":[
                  {"rule":"phone","value":"^[6-9][0-9]{9}$","message":"10 digits"}]}]""";
        assertEquals(0, errors(defs, "{\"p\":\"9876543210\"}"));
        assertEquals(1, errors(defs, "{\"p\":\"1234567890\"}"));
    }
}

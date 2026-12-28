package com.sdui.platform.validation;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** Demo validator: checks the PAN format only. Replace with a call to a real verification service. */
@Component("pan-verify")
public class PanVerifier implements AsyncValidator {

    private static final Pattern PAN = Pattern.compile("^[A-Z]{5}[0-9]{4}[A-Z]$");

    @Override
    public boolean isValid(JsonNode value) {
        return value != null && value.isTextual() && PAN.matcher(value.asText().toUpperCase()).matches();
    }
}

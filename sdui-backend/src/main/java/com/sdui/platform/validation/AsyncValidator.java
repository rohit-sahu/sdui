package com.sdui.platform.validation;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * Remote/business checks referenced from screen JSON: { "rule": "async", "ref": "pan-verify" }.
 * Implement as a Spring bean named after the ref. Runs on blur (via /validate) AND again on submit.
 */
public interface AsyncValidator {
    boolean isValid(JsonNode value);
}

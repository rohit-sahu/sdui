package com.sdui.platform.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotBlank;
import java.util.List;

/** Request/response contracts. They mirror packages/sdui-react/src/schema/types.ts. */
public final class Dto {

    private Dto() {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record JourneyResponse(
            String status,                 // SCREEN | PROCESSING | COMPLETED | ERROR | REDIRECT
            JsonNode screen,
            List<FieldError> errors,
            JourneyInfo journey,
            JsonNode message,
            String redirectUrl,
            Integer pollAfterMs,
            String outcome) {                  // B8: APPROVED | REJECTED on COMPLETED

        /** The form used before B8. */
        public JourneyResponse(String status, JsonNode screen, List<FieldError> errors, JourneyInfo journey,
                               JsonNode message, String redirectUrl, Integer pollAfterMs) {
            this(status, screen, errors, journey, message, redirectUrl, pollAfterMs, null);
        }
    }

    public record JourneyInfo(String id, String stage) {}

    public record FieldError(String path, JsonNode message) {}

    public record StartRequest(@NotBlank String productCode, String channel, String locale, JsonNode context) {}

    public record SubmitRequest(@NotBlank String actionId, String target, JsonNode data) {}

    public record BackRequest(String taskId) {}

    public record DraftRequest(JsonNode data) {}

    public record ValidateRequest(@NotBlank String ref, JsonNode value, JsonNode data) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record AsyncResult(boolean valid, JsonNode message) {}

    public record ErrorBody(String code, String message) {}

    public record ProductInfo(String code, String name) {}
}

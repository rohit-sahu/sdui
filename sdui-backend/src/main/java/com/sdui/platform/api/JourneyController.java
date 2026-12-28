package com.sdui.platform.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.sdui.platform.api.Dto.AsyncResult;
import com.sdui.platform.api.Dto.BackRequest;
import com.sdui.platform.api.Dto.DraftRequest;
import com.sdui.platform.api.Dto.JourneyResponse;
import com.sdui.platform.api.Dto.StartRequest;
import com.sdui.platform.api.Dto.SubmitRequest;
import com.sdui.platform.api.Dto.ValidateRequest;
import com.sdui.platform.journey.JourneyService;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Journey API consumed by packages/sdui-react/src/api/client.ts. Every response is no-store (tokens and personal data). */
@RestController
@RequestMapping("/api/v1/journeys")
public class JourneyController {

    private static final String STEP_TOKEN = "X-Step-Token";

    private final JourneyService service;

    public JourneyController(JourneyService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<JourneyResponse> start(@Valid @RequestBody StartRequest req) {
        JourneyResponse r = service.start(req);
        return ResponseEntity.created(URI.create("/api/v1/journeys/" + r.journey().id() + "/current"))
                .cacheControl(CacheControl.noStore()).body(r);
    }

    @GetMapping("/{id}/current")
    public ResponseEntity<JourneyResponse> current(@PathVariable("id") String id) {
        return reply(service.current(id));
    }

    @PostMapping("/{id}/steps/{taskId}/submit")
    public ResponseEntity<JourneyResponse> submit(@PathVariable("id") String id, @PathVariable("taskId") String taskId,
                                                  @RequestHeader(name = STEP_TOKEN, required = false) String token,
                                                  @Valid @RequestBody SubmitRequest req) {
        // Idempotency-Key is accepted but not stored: the step token + "task must still be active" check
        // already makes a double submit harmless (the second call gets 409).
        return reply(service.submit(id, taskId, token, req));
    }

    @PostMapping("/{id}/back")
    public ResponseEntity<JourneyResponse> back(@PathVariable("id") String id,
                                                @RequestHeader(name = STEP_TOKEN, required = false) String token,
                                                @RequestBody BackRequest req) {
        return reply(service.back(id, req.taskId(), token));
    }

    @PostMapping("/{id}/steps/{taskId}/actions/{actionId}")
    public ResponseEntity<JourneyResponse> action(@PathVariable("id") String id, @PathVariable("taskId") String taskId,
                                                  @PathVariable("actionId") String actionId,
                                                  @RequestHeader(name = STEP_TOKEN, required = false) String token,
                                                  @RequestBody(required = false) JsonNode payload) {
        return reply(service.action(id, taskId, token, actionId));
    }

    @PutMapping("/{id}/draft")
    public ResponseEntity<Void> draft(@PathVariable("id") String id, @RequestBody DraftRequest req) {
        service.saveDraft(id, req.data());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/validate")
    public ResponseEntity<AsyncResult> validate(@PathVariable("id") String id, @Valid @RequestBody ValidateRequest req) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.validateAsync(id, req));
    }

    @PostMapping(path = "/{id}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<JsonNode> upload(@PathVariable("id") String id, @RequestPart("file") MultipartFile file,
                                           @RequestParam(name = "documentType", required = false) String documentType) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.upload(id, file, documentType));
    }

    /** 422 when the response carries field errors, 200 otherwise. */
    private static ResponseEntity<JourneyResponse> reply(JourneyResponse r) {
        boolean invalid = r.errors() != null && !r.errors().isEmpty();
        return ResponseEntity.status(invalid ? HttpStatus.UNPROCESSABLE_ENTITY : HttpStatus.OK)
                .cacheControl(CacheControl.noStore()).body(r);
    }
}

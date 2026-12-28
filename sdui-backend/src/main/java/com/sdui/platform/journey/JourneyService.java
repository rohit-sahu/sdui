package com.sdui.platform.journey;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sdui.platform.api.ApiException;
import com.sdui.platform.api.Dto.AsyncResult;
import com.sdui.platform.api.Dto.FieldError;
import com.sdui.platform.api.Dto.JourneyInfo;
import com.sdui.platform.api.Dto.JourneyResponse;
import com.sdui.platform.api.Dto.StartRequest;
import com.sdui.platform.api.Dto.SubmitRequest;
import com.sdui.platform.api.Dto.ValidateRequest;
import com.sdui.platform.catalog.ConfigCatalog;
import com.sdui.platform.catalog.PinnedConfig;
import com.sdui.platform.catalog.ProductDef;
import com.sdui.platform.json.Jn;
import com.sdui.platform.security.StepTokenService;
import com.sdui.platform.upload.UploadService;
import com.sdui.platform.validation.AsyncValidator;
import com.sdui.platform.validation.DynamicOptionValidator;
import com.sdui.platform.validation.ScreenSanitizer;
import com.sdui.platform.validation.ServerValidator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.TaskService;
import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.task.api.Task;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * The heart of the platform. Flowable decides WHICH screen comes next (BPMN user task + gateways + DMN);
 * this service turns the active task into a screen, and checks everything the client sends.
 * One transaction covers journey data, Flowable state and the audit row, so they cannot drift apart.
 */
@Service
public class JourneyService {

    private static final String ACTIVE = "ACTIVE";
    private static final String COMPLETED = "COMPLETED";
    private static final String ERROR = "ERROR";
    private static final int MAX_DATA_CHARS = 200_000;
    private static final Pattern SAFE_TOKEN = Pattern.compile("^[A-Za-z0-9_-]{1,32}$");

    private final JourneyStore store;
    private final ConfigCatalog catalog;
    private final RuntimeService runtime;
    private final TaskService tasks;
    private final ScreenSanitizer sanitizer;
    private final ServerValidator validator;
    private final StepTokenService tokens;
    private final AuditService audit;
    private final UploadService uploads;
    private final Map<String, AsyncValidator> asyncValidators;
    private final PinnedConfig pinned;
    private final OutcomeResolver outcomes;
    private final FailedJobDetector failedJobs;
    private final ClientCapabilities capabilities;
    private final DynamicOptionValidator dynamicOptions;

    public JourneyService(JourneyStore store, ConfigCatalog catalog, RuntimeService runtime, TaskService tasks,
                          ScreenSanitizer sanitizer, ServerValidator validator, StepTokenService tokens,
                          AuditService audit, UploadService uploads, Map<String, AsyncValidator> asyncValidators,
                          PinnedConfig pinned,
                          OutcomeResolver outcomes, FailedJobDetector failedJobs,
                          ClientCapabilities capabilities, DynamicOptionValidator dynamicOptions) {
        this.store = store;
        this.catalog = catalog;
        this.runtime = runtime;
        this.tasks = tasks;
        this.sanitizer = sanitizer;
        this.validator = validator;
        this.tokens = tokens;
        this.audit = audit;
        this.uploads = uploads;
        this.asyncValidators = asyncValidators;
        this.pinned = pinned;
        this.outcomes = outcomes;
        this.failedJobs = failedJobs;
        this.capabilities = capabilities;
        this.dynamicOptions = dynamicOptions;
    }

    // ------------------------------------------------------------------ start / resume

    @Transactional
    public JourneyResponse start(StartRequest req) {
        ProductDef product = catalog.product(req.productCode());
        String id = UUID.randomUUID().toString();
        JourneyEntity e = new JourneyEntity(id, product.code(), safe(req.channel(), "WEB"), safe(req.locale(), "en-IN"));
        e.setOwnerSub(com.sdui.platform.security.CurrentUser.subject());   // S1/S2: the journey belongs to the signed-in user
        e.setConfigVersion(pinned.currentVersion());
        store.save(e);

        Map<String, Object> vars = new HashMap<>();
        vars.put("journeyId", id);
        vars.put("productCode", product.code());
        ProcessInstance pi;
        try {
            pi = runtime.startProcessInstanceByKey(product.processKey(), id, vars);   // pins the process version
        } catch (org.flowable.common.engine.api.FlowableObjectNotFoundException ex) {
            throw new IllegalStateException("Product " + product.code() + " points to process '" + product.processKey() + "', which is not deployed", ex);
        }
        e.setProcessInstanceId(pi.getId());
        audit.record(id, "START", null, product.code());
        return render(e, null, null);
    }

    @Transactional
    public JourneyResponse current(String journeyId) {
        return render(store.requireOwned(journeyId), null, null);
    }

    // ------------------------------------------------------------------ submit

    @Transactional
    public JourneyResponse submit(String journeyId, String taskId, String stepToken, SubmitRequest req) {
        JourneyEntity e = store.requireOwned(journeyId);
        Task task = requireCurrentTask(e, taskId, stepToken);
        JsonNode screen = screenFor(e, task.getFormKey());

        // The action must be declared on THIS screen. "validate: false" comes from our config, never from the client.
        JsonNode action = findAction(screen, req.actionId());
        String actionType = action == null ? "" : action.path("type").asText();
        if (!"SUBMIT".equals(actionType) && !"NAVIGATE".equals(actionType)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "UNKNOWN_ACTION", "This action is not available on this screen.");
        }
        checkSize(req.data());

        JsonNode sections = screen.get("sections");
        ObjectNode candidate = sanitizer.apply(sections, store.data(e), req.data(), journeyId);

        if (action.path("validate").asBoolean(true)) {
            List<FieldError> errors = new java.util.ArrayList<>(validator.validate(sections, candidate));
            // R5: options from an API data source are checked against what that source returns now
            errors.addAll(dynamicOptions.check(sections, candidate,
                    errors.stream().map(FieldError::path).collect(java.util.stream.Collectors.toSet())));
            if (!errors.isEmpty()) {
                audit.record(journeyId, "VALIDATION_FAILED", task.getTaskDefinitionKey(), errors.size() + " field(s)");
                // Same task again, with the submitted values echoed back so the client keeps what the user typed.
                return new JourneyResponse("SCREEN", buildScreen(e, task, candidate), errors,
                        info(e, task.getTaskDefinitionKey()), null, null, null);
            }
        }

        store.setData(e, candidate);
        Map<String, Object> routingVars = catalog.product(e.getProductCode()).routing(candidate);
        List<String> history = store.history(e);
        history.add(task.getTaskDefinitionKey());
        store.setHistory(e, history);

        tasks.complete(task.getId(), routingVars);   // gateways, DMN and service tasks run now; the next user task becomes active
        audit.record(journeyId, "SUBMIT", task.getTaskDefinitionKey(), req.actionId());
        return render(e, null, null);
    }

    // ------------------------------------------------------------------ back

    @Transactional
    public JourneyResponse back(String journeyId, String taskId, String stepToken) {
        JourneyEntity e = store.requireOwned(journeyId);
        Task task = requireCurrentTask(e, taskId, stepToken);
        JsonNode meta = screenFor(e, task.getFormKey()).path("meta");
        List<String> history = store.history(e);
        if (!meta.path("allowBack").asBoolean(true) || history.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "BACK_NOT_ALLOWED", "You cannot go back from this step.");
        }
        String target = history.remove(history.size() - 1);
        runtime.createChangeActivityStateBuilder()
                .processInstanceId(e.getProcessInstanceId())
                .moveActivityIdTo(task.getTaskDefinitionKey(), target)
                .changeState();
        store.setHistory(e, history);
        audit.record(journeyId, "BACK", task.getTaskDefinitionKey(), "to " + target);
        return render(e, null, null);
    }

    // ------------------------------------------------------------------ custom screen actions

    /** Extension point for CALL_API actions (for example "resend OTP"). No handlers ship yet; it re-renders the step. */
    @Transactional
    public JourneyResponse action(String journeyId, String taskId, String stepToken, String actionId) {
        JourneyEntity e = store.requireOwned(journeyId);
        Task task = requireCurrentTask(e, taskId, stepToken);
        JsonNode action = findAction(screenFor(e, task.getFormKey()), actionId);
        if (action == null || !"CALL_API".equals(action.path("type").asText())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "UNKNOWN_ACTION", "This action is not available on this screen.");
        }
        audit.record(journeyId, "ACTION", task.getTaskDefinitionKey(), actionId);
        return render(e, null, null);
    }

    // ------------------------------------------------------------------ draft / async validation / upload

    /** Autosave. Same whitelist as submit (current screen only), but no validation. */
    @Transactional
    public void saveDraft(String journeyId, JsonNode data) {
        JourneyEntity e = store.requireOwned(journeyId);
        Task task = ACTIVE.equals(e.getStatus()) ? activeTask(e) : null;
        if (task == null) {
            throw stale();
        }
        checkSize(data);
        JsonNode sections = screenFor(e, task.getFormKey()).get("sections");
        store.setData(e, sanitizer.apply(sections, store.data(e), data, journeyId));
    }

    @Transactional(readOnly = true)
    public AsyncResult validateAsync(String journeyId, ValidateRequest req) {
        store.requireOwned(journeyId);
        AsyncValidator validator = asyncValidators.get(req.ref());
        if (validator == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "UNKNOWN_VALIDATOR", "Unknown validator");
        }
        return new AsyncResult(req.value() != null && validator.isValid(req.value()), null);
    }

    @Transactional(readOnly = true)
    public ObjectNode upload(String journeyId, MultipartFile file, String documentType) {
        store.requireOwned(journeyId);
        return uploads.store(journeyId, file, documentType);
    }

    // ------------------------------------------------------------------ rendering

    private JourneyResponse render(JourneyEntity e, JsonNode dataOverride, List<FieldError> errors) {
        if (COMPLETED.equals(e.getStatus())) {
            return completed(e);
        }
        if (ERROR.equals(e.getStatus())) {
            return failed(e);
        }
        Task task = activeTask(e);
        if (task == null) {
            if (runtime.createProcessInstanceQuery().processInstanceId(e.getProcessInstanceId()).count() == 0) {
                e.setStatus(COMPLETED);
                audit.record(e.getId(), "COMPLETE", null, null);
                return completed(e);
            }
            if (failedJobs.hasFailedJob(e.getProcessInstanceId())) {
                e.setStatus(ERROR);
                audit.record(e.getId(), "ERROR", null, "background job failed");
                return failed(e);
            }
            // An async job is still running: tell the client to poll /current.
            return new JourneyResponse("PROCESSING", null, null, info(e, "PROCESSING"), null, null, 1500);
        }
        JsonNode data = dataOverride != null ? dataOverride : store.data(e);
        return new JourneyResponse("SCREEN", buildScreen(e, task, data), errors, info(e, task.getTaskDefinitionKey()),
                null, null, null);
    }

    /** Screen template (product override, then shared) + journey data + a fresh step token for this task. */
    private ObjectNode buildScreen(JourneyEntity e, Task task, JsonNode data) {
        ObjectNode screen = screenFor(e, task.getFormKey()).deepCopy();   // never mutate the cached tree
        screen.set("data", Jn.deepMerge(screen.get("data"), data));
        screen.put("taskId", task.getId());
        screen.put("stepToken", tokens.issue(e.getId(), task.getId()));

        JsonNode existing = screen.get("meta");
        ObjectNode meta = existing != null && existing.isObject() ? (ObjectNode) existing : screen.putObject("meta");
        boolean back = meta.path("allowBack").asBoolean(true) && !store.history(e).isEmpty();
        meta.put("allowBack", back);
        if (!meta.has("locale") && e.getLocale() != null) {
            meta.put("locale", e.getLocale());
        }
        if (!back && screen.get("actions") instanceof ArrayNode actions) {
            ArrayNode kept = Jn.MAPPER.createArrayNode();
            for (JsonNode a : actions) {
                if (!"BACK".equals(a.path("type").asText())) {
                    kept.add(a);
                }
            }
            screen.set("actions", kept);
        }
        return screen;
    }

    private JourneyResponse completed(JourneyEntity e) {
        return new JourneyResponse("COMPLETED", null, null, info(e, "COMPLETED"), null, null, null,
                outcomes.resolve(e.getProcessInstanceId()));
    }

    /** B5/B7: a background step failed for good. The user sees a message instead of an endless spinner. */
    private static JourneyResponse failed(JourneyEntity e) {
        JsonNode msg = Jn.MAPPER.createObjectNode()
                .put("key", "journey.error")
                .put("default", "We could not complete this step. Please contact support and quote your reference.");
        return new JourneyResponse("ERROR", null, null, info(e, "ERROR"), msg, null, null);
    }

    private static JourneyInfo info(JourneyEntity e, String stage) {
        return new JourneyInfo(e.getId(), stage);
    }

    // ------------------------------------------------------------------ helpers

    /** F1: the screen of this journey, adapted to the components the calling client can render (see ClientCapabilities). */
    private JsonNode screenFor(JourneyEntity e, String formKey) {
        return capabilities.adapt(pinned.screen(e, formKey));
    }

    private Task activeTask(JourneyEntity e) {
        if (e.getProcessInstanceId() == null) {
            return null;
        }
        List<Task> list = tasks.createTaskQuery().processInstanceId(e.getProcessInstanceId())
                .active().orderByTaskCreateTime().desc().list();
        return list.isEmpty() ? null : list.get(0);
    }

    /**
     * The step token must match this journey and task, and that task must still be the active one.
     * Stale, replayed or double-submitted requests get 409, and the client reloads /current.
     * (An expired or forged token also gets 409, so a long-idle user is simply reloaded.)
     */
    private Task requireCurrentTask(JourneyEntity e, String taskId, String stepToken) {
        if (!ACTIVE.equals(e.getStatus()) || !tokens.verify(stepToken, e.getId(), taskId)) {
            throw stale();
        }
        Task task = activeTask(e);
        if (task == null || !task.getId().equals(taskId)) {
            throw stale();
        }
        return task;
    }

    private static JsonNode findAction(JsonNode screen, String actionId) {
        if (actionId == null) {
            return null;
        }
        for (JsonNode a : screen.path("actions")) {
            if (actionId.equals(a.path("id").asText())) {
                return a;
            }
        }
        return null;
    }

    private static void checkSize(JsonNode data) {
        if (data != null && data.toString().length() > MAX_DATA_CHARS) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "DATA_TOO_LARGE", "The submitted data is too large.");
        }
    }

    private static ApiException stale() {
        return new ApiException(HttpStatus.CONFLICT, "STALE_STEP", "This step is no longer current. Please reload.");
    }

    private static String safe(String value, String fallback) {
        return value != null && SAFE_TOKEN.matcher(value).matches() ? value : fallback;
    }
}

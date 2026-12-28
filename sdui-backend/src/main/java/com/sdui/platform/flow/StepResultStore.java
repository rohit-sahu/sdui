package com.sdui.platform.flow;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.sdui.platform.json.Jn;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

/**
 * B4: Back does not undo service tasks, so a task would run again on the way forward. A delegate wraps its work in
 * getOrCompute(): the same input gives the stored result, a CHANGED input runs the work again (and keeps the old row).
 * Runs inside the caller's transaction, so a failed submit stores nothing.
 * Limit: two concurrent first runs with the same input collide on the primary key. The step token already prevents
 * concurrent submits of one task.
 */
@Component
public class StepResultStore {

    private final StepResultRepository repo;

    public StepResultStore(StepResultRepository repo) {
        this.repo = repo;
    }

    public JsonNode getOrCompute(String journeyId, String stepKey, JsonNode input, Supplier<JsonNode> compute) {
        String hash = sha256(input.toString());
        String id = journeyId + ":" + stepKey + ":" + hash;
        Optional<StepResult> existing = repo.findById(id);
        if (existing.isPresent()) {
            return parse(existing.get().getResultJson());
        }
        JsonNode result = compute.get();
        repo.saveAndFlush(new StepResult(id, journeyId, stepKey, hash, result.toString()));
        return result;
    }

    private static JsonNode parse(String json) {
        try {
            return Jn.MAPPER.readTree(json);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Corrupt stored step result", e);
        }
    }

    private static String sha256(String s) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}

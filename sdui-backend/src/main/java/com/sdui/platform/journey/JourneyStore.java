package com.sdui.platform.journey;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sdui.platform.api.ApiException;
import com.sdui.platform.json.Jn;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** Journey data lives here (JSON column), NOT in Flowable variables. Flowable only gets small routing variables. */
@Component
public class JourneyStore {

    private static final Pattern ID = Pattern.compile("^[0-9a-fA-F-]{36}$");

    private final JourneyRepository repo;

    public JourneyStore(JourneyRepository repo) {
        this.repo = repo;
    }

    public JourneyEntity require(String id) {
        if (id == null || !ID.matcher(id).matches()) {
            throw notFound();
        }
        return repo.findById(id).orElseThrow(JourneyStore::notFound);
    }

    /**
     * S1/S2: the journey, but only when the signed-in user owns it. A journey of someone else, a journey without an owner and
     * an unknown id all give the same 404, so ids cannot be probed. Used by the API entry points (JourneyService).
     * Flowable delegates keep using require(): they run without a signed-in user (async jobs).
     */
    public JourneyEntity requireOwned(String id) {
        JourneyEntity e = require(id);
        String sub = com.sdui.platform.security.CurrentUser.subject();
        if (e.getOwnerSub() == null || !e.getOwnerSub().equals(sub)) {
            throw notFound();
        }
        return e;
    }

    public JourneyEntity save(JourneyEntity e) {
        return repo.saveAndFlush(e);
    }

    public ObjectNode data(JourneyEntity e) {
        try {
            JsonNode n = Jn.MAPPER.readTree(e.getDataJson());
            return n instanceof ObjectNode o ? o : Jn.MAPPER.createObjectNode();
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Corrupt journey data for " + e.getId(), ex);
        }
    }

    public ObjectNode dataOf(String journeyId) {
        return data(require(journeyId));
    }

    public void setData(JourneyEntity e, ObjectNode data) {
        e.setDataJson(data.toString());
    }

    /** Used by Flowable delegates to write a server-computed value (inside the same transaction). */
    public void setValue(String journeyId, String path, JsonNode value) {
        JourneyEntity e = require(journeyId);
        ObjectNode data = data(e);
        Jn.set(data, path, value);
        setData(e, data);
    }

    public List<String> history(JourneyEntity e) {
        try {
            List<String> out = new ArrayList<>();
            JsonNode n = Jn.MAPPER.readTree(e.getHistoryJson());
            if (n instanceof ArrayNode a) {
                a.forEach(x -> out.add(x.asText()));
            }
            return out;
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Corrupt journey history for " + e.getId(), ex);
        }
    }

    public void setHistory(JourneyEntity e, List<String> history) {
        ArrayNode a = Jn.MAPPER.createArrayNode();
        history.forEach(a::add);
        e.setHistoryJson(a.toString());
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "JOURNEY_NOT_FOUND", "Journey not found");
    }
}

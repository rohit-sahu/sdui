package com.sdui.platform.journey;

import java.util.Map;
import org.flowable.engine.HistoryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * B8: tells the host app HOW a journey ended. The outcome comes from the BPMN end event the process reached.
 * Add a line to BY_END_EVENT when a process gets a new end event. Needs history-level audit or higher (it is set).
 */
@Component
public class OutcomeResolver {

    private static final Logger log = LoggerFactory.getLogger(OutcomeResolver.class);

    /** End event id in the BPMN, to the outcome the client sees. */
    private static final Map<String, String> BY_END_EVENT = Map.of(
            "endApproved", "APPROVED",
            "endRejected", "REJECTED");

    private final HistoryService history;

    public OutcomeResolver(HistoryService history) {
        this.history = history;
    }

    /** Null when unknown (no process instance, or an end event without a mapping). */
    public String resolve(String processInstanceId) {
        if (processInstanceId == null) {
            return null;
        }
        for (Map.Entry<String, String> end : BY_END_EVENT.entrySet()) {
            long n = history.createHistoricActivityInstanceQuery()
                    .processInstanceId(processInstanceId).activityId(end.getKey()).finished().count();
            if (n > 0) {
                return end.getValue();
            }
        }
        log.warn("Process instance {} ended without a mapped end event. No outcome reported.", processInstanceId);
        return null;
    }
}

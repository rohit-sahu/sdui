package com.sdui.platform.journey;

import com.sdui.platform.config.CorrelationIdFilter;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

@Component
public class AuditService {

    private final JourneyEventRepository events;

    public AuditService(JourneyEventRepository events) {
        this.events = events;
    }

    /** S13 (part): stores the correlation id of the current request, when there is one. Actor and client address need S1. */
    public void record(String journeyId, String type, String taskKey, String detail) {
        JourneyEvent event = new JourneyEvent(journeyId, type, taskKey, detail);
        event.setCorrelationId(MDC.get(CorrelationIdFilter.MDC_KEY));
        events.save(event);
    }
}

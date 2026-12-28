package com.sdui.platform.journey;

import org.springframework.stereotype.Component;

@Component
public class AuditService {

    private final JourneyEventRepository events;

    public AuditService(JourneyEventRepository events) {
        this.events = events;
    }

    public void record(String journeyId, String type, String taskKey, String detail) {
        events.save(new JourneyEvent(journeyId, type, taskKey, detail));
    }
}

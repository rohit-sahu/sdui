package com.sdui.platform.flow;

import com.fasterxml.jackson.databind.node.TextNode;
import com.sdui.platform.journey.JourneyStore;
import java.time.Instant;
import org.flowable.engine.delegate.DelegateExecution;
import org.flowable.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/** Demo submit step: creates an application reference. Replace with the call to your core system. */
@Component("submitApplicationDelegate")
public class SubmitApplicationDelegate implements JavaDelegate {

    private final JourneyStore store;

    public SubmitApplicationDelegate(JourneyStore store) {
        this.store = store;
    }

    @Override
    public void execute(DelegateExecution execution) {
        String journeyId = (String) execution.getVariable("journeyId");
        String ref = "APP-" + journeyId.substring(0, 8).toUpperCase();
        store.setValue(journeyId, "application.ref", TextNode.valueOf(ref));
        store.setValue(journeyId, "application.submittedAt", TextNode.valueOf(Instant.now().toString()));
    }
}

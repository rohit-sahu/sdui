package com.sdui.platform.flow;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.IntNode;
import com.sdui.platform.journey.JourneyStore;
import com.sdui.platform.json.Jn;
import org.flowable.engine.delegate.DelegateExecution;
import org.flowable.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/**
 * Demo credit check: a deterministic fake score from income. Replace the body with a call to a credit
 * bureau connector. The score goes to the journey data (shown on the review screen) and to a small
 * process variable that the DMN table routes on.
 */
@Component("creditCheckDelegate")
public class CreditCheckDelegate implements JavaDelegate {

    private final JourneyStore store;

    public CreditCheckDelegate(JourneyStore store) {
        this.store = store;
    }

    @Override
    public void execute(DelegateExecution execution) {
        String journeyId = (String) execution.getVariable("journeyId");
        JsonNode income = Jn.get(store.dataOf(journeyId), "applicant.monthlyIncome");
        double monthly = income != null && income.isNumber() ? income.asDouble() : 0;
        int score = (int) Math.min(900, 400 + monthly / 200);
        store.setValue(journeyId, "scoring.creditScore", IntNode.valueOf(score));
        execution.setVariable("creditScore", score);
    }
}

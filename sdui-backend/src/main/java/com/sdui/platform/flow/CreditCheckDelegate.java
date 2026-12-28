package com.sdui.platform.flow;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.IntNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sdui.platform.journey.JourneyStore;
import com.sdui.platform.json.Jn;
import org.flowable.engine.delegate.DelegateExecution;
import org.flowable.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/**
 * Demo credit check: a deterministic fake score from income. Replace the body of the supplier with a call to a credit
 * bureau connector. The score goes to the journey data (shown on the review screen) and to a small
 * process variable that the DMN table routes on.
 *
 * B4: the work runs through StepResultStore, so going Back and forward with the same income does not call the bureau
 * twice. A changed income runs the check again.
 */
@Component("creditCheckDelegate")
public class CreditCheckDelegate implements JavaDelegate {

    private final JourneyStore store;
    private final StepResultStore results;

    public CreditCheckDelegate(JourneyStore store, StepResultStore results) {
        this.store = store;
        this.results = results;
    }

    @Override
    public void execute(DelegateExecution execution) {
        String journeyId = (String) execution.getVariable("journeyId");
        JsonNode income = Jn.get(store.dataOf(journeyId), "applicant.monthlyIncome");
        double monthly = income != null && income.isNumber() ? income.asDouble() : 0;

        ObjectNode input = Jn.MAPPER.createObjectNode().put("monthlyIncome", monthly);
        JsonNode result = results.getOrCompute(journeyId, execution.getCurrentActivityId(), input, () -> {
            int s = (int) Math.min(900, 400 + monthly / 200);
            return Jn.MAPPER.createObjectNode().put("score", s);
        });

        int score = result.path("score").asInt();
        store.setValue(journeyId, "scoring.creditScore", IntNode.valueOf(score));
        execution.setVariable("creditScore", score);
    }
}

package com.sdui.platform.flow;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.IntNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sdui.platform.integration.CreditBureauPort;
import com.sdui.platform.journey.JourneyStore;
import com.sdui.platform.json.Jn;
import org.flowable.engine.delegate.DelegateExecution;
import org.flowable.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

/**
 * Asks the credit bureau (B11: a CreditBureauPort adapter, a mock today) and records the score in the journey data and in a small
 * process variable that the DMN routes on.
 * B4: the call runs through StepResultStore, so going Back and forward with the same income does not call the bureau twice.
 * Not built yet: timeouts, retries, circuit breaker, async execution (B14).
 */
@Component("creditCheckDelegate")
public class CreditCheckDelegate implements JavaDelegate {

    private final JourneyStore store;
    private final StepResultStore results;
    private final CreditBureauPort bureau;

    public CreditCheckDelegate(JourneyStore store, StepResultStore results, CreditBureauPort bureau) {
        this.store = store;
        this.results = results;
        this.bureau = bureau;
    }

    @Override
    public void execute(DelegateExecution execution) {
        String journeyId = (String) execution.getVariable("journeyId");
        JsonNode income = Jn.get(store.dataOf(journeyId), "applicant.monthlyIncome");
        double monthly = income != null && income.isNumber() ? income.asDouble() : 0;

        ObjectNode input = Jn.MAPPER.createObjectNode().put("monthlyIncome", monthly);
        JsonNode result = results.getOrCompute(journeyId, execution.getCurrentActivityId(), input, () ->
                Jn.MAPPER.createObjectNode().put("score", bureau.check(new CreditBureauPort.CreditRequest(journeyId, monthly)).score()));

        int score = result.path("score").asInt();
        store.setValue(journeyId, "scoring.creditScore", IntNode.valueOf(score));
        execution.setVariable("creditScore", score);
    }
}

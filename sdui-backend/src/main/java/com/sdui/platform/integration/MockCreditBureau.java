package com.sdui.platform.integration;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** D-4 C: a deterministic fake score from income (the same formula the demo delegate used). */
@Component
@ConditionalOnProperty(name = "sdui.credit-bureau.adapter", havingValue = "mock", matchIfMissing = true)
public class MockCreditBureau implements CreditBureauPort, PlaceholderAdapter {

    @Override
    public CreditReport check(CreditRequest request) {
        int score = (int) Math.min(900, 400 + request.monthlyIncome() / 200);
        return new CreditReport(score, "mock");
    }

    @Override
    public String describe() {
        return "credit bureau: mock";
    }
}

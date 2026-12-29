package com.sdui.platform.integration;

/** B11: the credit bureau. Add a real adapter and set sdui.credit-bureau.adapter to its name. */
public interface CreditBureauPort {

    record CreditRequest(String journeyId, double monthlyIncome) {}

    record CreditReport(int score, String source) {}

    CreditReport check(CreditRequest request);
}

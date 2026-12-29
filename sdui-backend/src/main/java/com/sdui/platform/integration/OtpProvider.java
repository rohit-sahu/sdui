package com.sdui.platform.integration;

/**
 * S14: sends and checks one-time codes. Only the port and a mock exist: the OTP step is NOT wired into the journey yet
 * (it needs a BPMN step and a CALL_API handler with rate limits, see B3).
 */
public interface OtpProvider {

    /** Sends a code and returns an opaque challenge id. */
    String send(String subject, String destination);

    /** True when the code matches an unexpired challenge that still has attempts left. A challenge works once. */
    boolean verify(String challengeId, String code);
}

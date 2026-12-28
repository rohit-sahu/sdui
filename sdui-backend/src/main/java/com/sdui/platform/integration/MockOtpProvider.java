package com.sdui.platform.integration;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** D-6: no message is sent. Every challenge accepts the configured code (SDUI_OTP_MOCK_CODE), 5 attempts, 5 minutes. In memory. */
@Component
@ConditionalOnProperty(name = "sdui.otp.provider", havingValue = "mock", matchIfMissing = true)
public class MockOtpProvider implements OtpProvider, PlaceholderAdapter {

    private static final Logger log = LoggerFactory.getLogger(MockOtpProvider.class);

    private record Challenge(Instant expires, AtomicInteger attempts) {}

    private final String code;
    private final Duration ttl;
    private final int maxAttempts;
    private final Clock clock;
    private final Map<String, Challenge> challenges = new ConcurrentHashMap<>();

    @Autowired
    public MockOtpProvider(@Value("${sdui.otp.mock-code:123456}") String code) {
        this(code, Duration.ofMinutes(5), 5, Clock.systemUTC());
    }

    MockOtpProvider(String code, Duration ttl, int maxAttempts, Clock clock) {
        this.code = code;
        this.ttl = ttl;
        this.maxAttempts = maxAttempts;
        this.clock = clock;
    }

    @Override
    public String send(String subject, String destination) {
        Instant now = clock.instant();
        challenges.entrySet().removeIf(e -> now.isAfter(e.getValue().expires()));
        String id = UUID.randomUUID().toString();
        challenges.put(id, new Challenge(now.plus(ttl), new AtomicInteger()));
        String d = destination == null ? "" : destination;
        log.info("MOCK OTP: no message was sent to ***{}", d.substring(Math.max(0, d.length() - 2)));
        return id;
    }

    @Override
    public boolean verify(String challengeId, String candidate) {
        Challenge c = challengeId == null ? null : challenges.get(challengeId);
        if (c == null || candidate == null) {
            return false;
        }
        if (clock.instant().isAfter(c.expires()) || c.attempts().incrementAndGet() > maxAttempts) {
            challenges.remove(challengeId);
            return false;
        }
        boolean ok = MessageDigest.isEqual(code.getBytes(StandardCharsets.UTF_8), candidate.getBytes(StandardCharsets.UTF_8));
        if (ok) {
            challenges.remove(challengeId);
        }
        return ok;
    }

    @Override
    public String describe() {
        return "otp: mock";
    }
}

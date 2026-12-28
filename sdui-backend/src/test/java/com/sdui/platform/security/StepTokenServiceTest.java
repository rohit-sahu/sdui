package com.sdui.platform.security;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sdui.platform.config.SduiProperties;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class StepTokenServiceTest {

    private final StepTokenService service = new StepTokenService(new SduiProperties(
            new SduiProperties.Security("0123456789abcdef0123456789abcdef", Duration.ofMinutes(5)), null, null, null));

    @Test
    void acceptsTheTokenForTheSameJourneyAndTask() {
        assertTrue(service.verify(service.issue("j1", "t1"), "j1", "t1"));
    }

    @Test
    void rejectsAnotherTaskOrJourney() {
        String token = service.issue("j1", "t1");
        assertFalse(service.verify(token, "j1", "t2"));
        assertFalse(service.verify(token, "j2", "t1"));
    }

    @Test
    void rejectsTamperedAndMissingTokens() {
        String token = service.issue("j1", "t1");
        int dot = token.indexOf('.');
        char c = token.charAt(dot + 1);
        String tampered = token.substring(0, dot + 1) + (c == 'A' ? 'B' : 'A') + token.substring(dot + 2);
        assertFalse(service.verify(tampered, "j1", "t1"));
        assertFalse(service.verify(null, "j1", "t1"));
        assertFalse(service.verify("garbage", "j1", "t1"));
    }
}

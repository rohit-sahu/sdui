package com.sdui.platform.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sdui.platform.config.SduiProperties;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** S8: a token is valid while its key is in the ring, new tokens use the active key, bad key material is refused. */
class StepTokenRotationTest {

    private static final String K1 = "0123456789abcdef0123456789abcdef";
    private static final String K2 = "fedcba9876543210fedcba9876543210";

    private static SduiProperties props() {
        return new SduiProperties(new SduiProperties.Security("unused", Duration.ofMinutes(5)), null, null, null);
    }

    private static StepKeyRing.Snapshot ring(String active, Map<String, String> keys) {
        Map<String, String> fields = new java.util.LinkedHashMap<>();
        fields.put("active", active);
        keys.forEach((kid, secret) -> fields.put("key_" + kid, secret));
        return StepKeyRing.parse(fields);
    }

    @Test
    void aRotatedRingStillAcceptsOldTokensUntilTheOldKeyIsRemoved() {
        StepKeyRing ring = StepKeyRing.fixed(K1);
        StepTokenService svc = new StepTokenService(ring, props());
        String old = svc.issue("j1", "t1");
        assertTrue(old.startsWith("k1."));

        ring.set(ring("k2", Map.of("k1", K1, "k2", K2)));
        assertTrue(svc.verify(old, "j1", "t1"), "the old key is still listed");
        String fresh = svc.issue("j1", "t1");
        assertTrue(fresh.startsWith("k2."));
        assertTrue(svc.verify(fresh, "j1", "t1"));

        ring.set(ring("k2", Map.of("k2", K2)));
        assertFalse(svc.verify(old, "j1", "t1"), "the old key was removed");
        assertTrue(svc.verify(fresh, "j1", "t1"));
    }

    @Test
    void tokensWithUnknownKidOrOldFormatAreRejected() {
        StepTokenService svc = new StepTokenService(StepKeyRing.fixed(K1), props());
        String token = svc.issue("j1", "t1");
        assertFalse(svc.verify("zz" + token.substring(token.indexOf('.')), "j1", "t1"));
        assertFalse(svc.verify(token.substring(token.indexOf('.') + 1), "j1", "t1"), "old two-part format");
        assertFalse(svc.verify("a.b.c.d", "j1", "t1"));
    }

    @Test
    void badKeyMaterialIsRefusedWithAClearMessage() {
        assertThrows(IllegalStateException.class, () -> StepKeyRing.parse(Map.of("key_k1", K1)));
        assertThrows(IllegalStateException.class, () -> StepKeyRing.parse(Map.of("active", "k2", "key_k1", K1)));
        assertThrows(IllegalStateException.class, () -> StepKeyRing.parse(Map.of("active", "k1", "key_k1", "short")));
        assertThrows(IllegalStateException.class, () -> StepKeyRing.parse(Map.of("active", "k1", "key_bad.kid", K1)));
        var e = assertThrows(IllegalStateException.class, () -> StepKeyRing.fixed("short"));
        assertEquals("sdui.security.step-token-secret must be at least 32 characters", e.getMessage());
    }
}

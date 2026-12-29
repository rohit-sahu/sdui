package com.sdui.platform.integration;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sdui.platform.config.SduiProperties;
import com.sdui.platform.json.Jn;
import com.sdui.platform.upload.LocalDiskDocumentStore;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.mock.env.MockEnvironment;

class PortsTest {

    // ---- credit bureau (B11)
    @Test
    void theMockBureauKeepsTheDemoScoring() {
        MockCreditBureau b = new MockCreditBureau();
        assertEquals(600, b.check(new CreditBureauPort.CreditRequest("j", 40000)).score());
        assertEquals(475, b.check(new CreditBureauPort.CreditRequest("j", 15000)).score());
        assertEquals(900, b.check(new CreditBureauPort.CreditRequest("j", 1e9)).score());
    }

    // ---- OTP (S14)
    private static final class TestClock extends Clock {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    @Test
    void theMockOtpAcceptsTheConfiguredCodeOnce() {
        MockOtpProvider otp = new MockOtpProvider("424242", Duration.ofMinutes(5), 5, new TestClock());
        String id = otp.send("user", "+919876543210");
        assertFalse(otp.verify(id, "000000"));
        assertTrue(otp.verify(id, "424242"));
        assertFalse(otp.verify(id, "424242"), "a challenge works once");
        assertFalse(otp.verify("unknown", "424242"));
        assertFalse(otp.verify(null, null));
    }

    @Test
    void theMockOtpLocksAfterTooManyAttemptsAndExpires() {
        TestClock clock = new TestClock();
        MockOtpProvider otp = new MockOtpProvider("424242", Duration.ofMinutes(5), 3, clock);
        String locked = otp.send("u", "123456");
        for (int i = 0; i < 3; i++) {
            assertFalse(otp.verify(locked, "bad"));
        }
        assertFalse(otp.verify(locked, "424242"), "locked even with the right code");

        String old = otp.send("u", "123456");
        clock.now = clock.now.plus(Duration.ofMinutes(6));
        assertFalse(otp.verify(old, "424242"), "expired");
    }

    // ---- placeholder guard
    private static PlaceholderAdapterGuard guard(boolean withAdapter, boolean allow, String... profiles) {
        DefaultListableBeanFactory f = new DefaultListableBeanFactory();
        if (withAdapter) {
            f.registerSingleton("mock", new MockCreditBureau());
        }
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles(profiles);
        return new PlaceholderAdapterGuard(f.getBeanProvider(PlaceholderAdapter.class), env, allow);
    }

    @Test
    void placeholderAdaptersAreRefusedInStageAndProdUnlessAllowed() {
        assertDoesNotThrow(() -> guard(true, false));
        assertThrows(IllegalStateException.class, () -> guard(true, false, "prod"));
        assertThrows(IllegalStateException.class, () -> guard(true, false, "stage"));
        assertDoesNotThrow(() -> guard(true, true, "prod"));
        assertDoesNotThrow(() -> guard(false, false, "prod"));
    }

    // ---- local disk documents (S4)
    @Test
    void theLocalStoreKeepsFilesPerJourney(@TempDir Path dir) {
        SduiProperties props = new SduiProperties(null, null, new SduiProperties.Uploads(dir.toString(), 1000, List.of("application/pdf")), null);
        LocalDiskDocumentStore store = new LocalDiskDocumentStore(props);
        String journey = UUID.randomUUID().toString();
        String file = UUID.randomUUID().toString();
        store.put(journey, file, new byte[] {1, 2, 3}, Jn.MAPPER.createObjectNode().put("id", file));
        assertNotNull(store.findMeta(journey, file));
        assertNull(store.findMeta(UUID.randomUUID().toString(), file), "another journey cannot see the file");
        assertNull(store.findMeta("../../etc", file));
        assertThrows(IllegalArgumentException.class, () -> store.put("../x", file, new byte[0], Jn.MAPPER.createObjectNode()));
    }
}

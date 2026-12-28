package com.sdui.platform.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class SecretGuardTest {

    private static SduiProperties props(String secret) {
        return new SduiProperties(new SduiProperties.Security(secret, Duration.ofMinutes(60)), null, null, null);
    }

    private static MockEnvironment env(String... profiles) {
        MockEnvironment e = new MockEnvironment();
        e.setActiveProfiles(profiles);
        return e;
    }

    @Test
    void devSecretIsAllowedInDevelopment() {
        assertDoesNotThrow(() -> new SecretGuard(props(SecretGuard.DEV_SECRET), env()));
    }

    @Test
    void devSecretIsRejectedInProd() {
        assertThrows(IllegalStateException.class, () -> new SecretGuard(props(SecretGuard.DEV_SECRET), env("prod")));
    }

    @Test
    void devSecretIsRejectedInStageAndDeployed() {
        assertThrows(IllegalStateException.class, () -> new SecretGuard(props(SecretGuard.DEV_SECRET), env("stage")));
        assertThrows(IllegalStateException.class, () -> new SecretGuard(props(SecretGuard.DEV_SECRET), env("deployed")));
    }

    @Test
    void missingSecretIsRejectedInProd() {
        assertThrows(IllegalStateException.class, () -> new SecretGuard(props(null), env("prod")));
    }

    @Test
    void realSecretIsAcceptedInProd() {
        assertDoesNotThrow(() -> new SecretGuard(props("a-real-secret-from-the-secret-store-0123456789"), env("prod")));
    }
}

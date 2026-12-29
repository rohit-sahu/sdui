package com.sdui.platform.security;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sdui.platform.config.SduiProperties;
import com.sdui.platform.config.SecretGuard;
import com.sdui.platform.config.VaultGuard;
import com.sdui.platform.vault.VaultSettings;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class VaultGuardTest {

    private static MockEnvironment env(String... profiles) {
        MockEnvironment e = new MockEnvironment();
        e.setActiveProfiles(profiles);
        return e;
    }

    private static VaultSettings vault(boolean enabled, String token, String role, String secret) {
        return new VaultSettings(enabled, "http://vault:8200", token, role, secret, "", "secret", "p", "transit", "k", 300);
    }

    @Test
    void developmentNeedsNothing() {
        assertDoesNotThrow(() -> new VaultGuard(vault(false, "", "", ""), env()));
    }

    @Test
    void stageAndProdRequireVaultWithCredentials() {
        assertThrows(IllegalStateException.class, () -> new VaultGuard(vault(false, "", "", ""), env("prod")));
        assertThrows(IllegalStateException.class, () -> new VaultGuard(vault(true, "", "", ""), env("stage")));
        assertThrows(IllegalStateException.class, () -> new VaultGuard(vault(true, "", "role", ""), env("prod")));
        assertDoesNotThrow(() -> new VaultGuard(vault(true, "", "role", "secret"), env("prod")));
        assertDoesNotThrow(() -> new VaultGuard(vault(true, "token", "", ""), env("stage")));
    }

    @Test
    void theDevelopmentStepSecretIsFineWhenKeysComeFromVault() {
        SduiProperties props = new SduiProperties(new SduiProperties.Security("dev-only-secret-change-me-0123456789abcdef", Duration.ofMinutes(5)), null, null, null);
        assertDoesNotThrow(() -> new SecretGuard(props, env("prod"), true));
        assertThrows(IllegalStateException.class, () -> new SecretGuard(props, env("prod"), false));
    }
}

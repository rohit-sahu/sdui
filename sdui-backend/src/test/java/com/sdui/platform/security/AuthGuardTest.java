package com.sdui.platform.security;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class AuthGuardTest {

    private static MockEnvironment env(String... profiles) {
        MockEnvironment e = new MockEnvironment();
        e.setActiveProfiles(profiles);
        return e;
    }

    @Test
    void developmentAcceptsAnything() {
        assertDoesNotThrow(() -> new AuthGuard("", env()));
        assertDoesNotThrow(() -> new AuthGuard("http://auth.example/realms/sdui", env()));
    }

    @Test
    void deployedProfilesNeedAnIssuer() {
        assertThrows(IllegalStateException.class, () -> new AuthGuard("", env("prod")));
        assertThrows(IllegalStateException.class, () -> new AuthGuard(null, env("stage")));
    }

    @Test
    void deployedProfilesRejectPlainHttpToARemoteHost() {
        assertThrows(IllegalStateException.class, () -> new AuthGuard("http://auth.example/realms/sdui", env("prod")));
    }

    @Test
    void deployedProfilesAcceptHttps() {
        assertDoesNotThrow(() -> new AuthGuard("https://auth.example/realms/sdui", env("prod")));
    }

    @Test
    void deployedProfilesAcceptLocalhostHttpForALocalTrial() {
        assertDoesNotThrow(() -> new AuthGuard("http://localhost:8180/realms/sdui", env("deployed")));
    }

    @Test
    void anInvalidUrlIsRejected() {
        assertThrows(IllegalStateException.class, () -> new AuthGuard("not a url", env("prod")));
    }
}

package com.sdui.platform.config;

import java.util.Arrays;
import java.util.Set;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * S8 (part): outside development the step-token secret must be set to something other than the default in application.yml.
 * Not covered yet: a key ring with key ids for rotation.
 */
@Component
public class SecretGuard {

    /** Must equal the default in application.yml. */
    static final String DEV_SECRET = "dev-only-secret-change-me-0123456789abcdef";

    private static final Set<String> NON_DEV_PROFILES = Set.of("deployed", "stage", "prod");

    public SecretGuard(SduiProperties props, Environment env) {
        boolean nonDev = Arrays.stream(env.getActiveProfiles()).anyMatch(NON_DEV_PROFILES::contains);
        String secret = props.security() == null ? null : props.security().stepTokenSecret();
        if (nonDev && (secret == null || DEV_SECRET.equals(secret))) {
            throw new IllegalStateException("sdui.security.step-token-secret is missing or is the development default. "
                    + "Set SDUI_STEP_TOKEN_SECRET to a random value of at least 32 characters.");
        }
    }
}

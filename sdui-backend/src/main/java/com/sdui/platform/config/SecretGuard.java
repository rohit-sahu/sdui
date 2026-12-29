package com.sdui.platform.config;

import java.util.Arrays;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * S8: outside development the step-token secret must be set to something other than the default in application.yml,
 * unless the keys come from Vault (then the property is not used, and VaultGuard checks the Vault settings).
 */
@Component
public class SecretGuard {

    /** Must equal the default in application.yml. */
    static final String DEV_SECRET = "dev-only-secret-change-me-0123456789abcdef";

    private static final Set<String> NON_DEV_PROFILES = Set.of("deployed", "stage", "prod");

    @Autowired
    public SecretGuard(SduiProperties props, Environment env, @Value("${sdui.vault.enabled:false}") boolean vaultEnabled) {
        boolean nonDev = Arrays.stream(env.getActiveProfiles()).anyMatch(NON_DEV_PROFILES::contains);
        String secret = props.security() == null ? null : props.security().stepTokenSecret();
        if (nonDev && !vaultEnabled && (secret == null || secret.isBlank() || DEV_SECRET.equals(secret))) {
            throw new IllegalStateException("sdui.security.step-token-secret is missing or is the development default. "
                    + "Set SDUI_STEP_TOKEN_SECRET to a random value of at least 32 characters, or enable Vault.");
        }
    }

    public SecretGuard(SduiProperties props, Environment env) {
        this(props, env, false);
    }
}

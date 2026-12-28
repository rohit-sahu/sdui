package com.sdui.platform.config;

import com.sdui.platform.vault.VaultSettings;
import java.util.Arrays;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/** D-3: stage and prod keep the step-token keys and the data key in Vault, so Vault must be on and have credentials. */
@Component
public class VaultGuard {

    private static final Logger log = LoggerFactory.getLogger(VaultGuard.class);
    private static final Set<String> NON_DEV_PROFILES = Set.of("deployed", "stage", "prod");

    public VaultGuard(VaultSettings s, Environment env) {
        boolean nonDev = Arrays.stream(env.getActiveProfiles()).anyMatch(NON_DEV_PROFILES::contains);
        if (!nonDev) {
            return;
        }
        if (!s.enabled()) {
            throw new IllegalStateException("Vault is not enabled. Stage and prod keep step-token keys and the data key in Vault (D-3). "
                    + "Set SDUI_VAULT_ENABLED=true.");
        }
        if (s.addr().isBlank()) {
            throw new IllegalStateException("VAULT_ADDR is not set.");
        }
        if (s.token().isBlank() && !s.usesAppRole()) {
            throw new IllegalStateException("Vault needs VAULT_ROLE_ID and VAULT_SECRET_ID (AppRole), or VAULT_TOKEN.");
        }
        if (s.addr().startsWith("http://")) {
            log.warn("Vault is reached over plain http ({}). Acceptable only on a private network. Use TLS for anything else.", s.addr());
        }
    }
}

package com.sdui.platform.integration;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * The real-data gate in code: stage and prod do not start with placeholder adapters (mock bureau, mock OTP, local-disk documents)
 * unless SDUI_ALLOW_MOCK_ADAPTERS=true. Replace the adapters (S4, B11, S14), do not leave the override on.
 */
@Component
public class PlaceholderAdapterGuard {

    private static final Logger log = LoggerFactory.getLogger(PlaceholderAdapterGuard.class);
    private static final Set<String> NON_DEV_PROFILES = Set.of("deployed", "stage", "prod");

    public PlaceholderAdapterGuard(ObjectProvider<PlaceholderAdapter> adapters, Environment env,
                                   @Value("${sdui.allow-mock-adapters:false}") boolean allow) {
        List<String> active = adapters.orderedStream().map(PlaceholderAdapter::describe).toList();
        if (active.isEmpty()) {
            return;
        }
        boolean nonDev = Arrays.stream(env.getActiveProfiles()).anyMatch(NON_DEV_PROFILES::contains);
        if (nonDev && !allow) {
            throw new IllegalStateException("Placeholder adapters are active: " + active
                    + ". They are not allowed in stage or prod. Configure real adapters, or set SDUI_ALLOW_MOCK_ADAPTERS=true for a rehearsal.");
        }
        log.warn("Placeholder adapters active: {}", active);
    }
}

package com.sdui.platform.catalog;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * B6: a bad processKey, a missing screen or a typo in a rule name stops the application at startup,
 * instead of surfacing later as a 409 or a 500. Set sdui.config.validate-on-startup=false to skip (not for production).
 */
@Component
public class ConfigStartupValidator {

    private static final Logger log = LoggerFactory.getLogger(ConfigStartupValidator.class);

    private final ConfigChecker checker;
    private final boolean enabled;

    public ConfigStartupValidator(ConfigChecker checker,
                                  @Value("${sdui.config.validate-on-startup:true}") boolean enabled) {
        this.checker = checker;
        this.enabled = enabled;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void validate() {
        if (!enabled) {
            log.warn("Configuration check on startup is DISABLED");
            return;
        }
        List<String> problems = checker.check();
        if (!problems.isEmpty()) {
            problems.forEach(p -> log.error("Configuration problem: {}", p));
            throw new IllegalStateException("Configuration is invalid (" + problems.size()
                    + " problem(s)). First: " + problems.get(0));
        }
        log.info("Configuration check passed");
    }
}

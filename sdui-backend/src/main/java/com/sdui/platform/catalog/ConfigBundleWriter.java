package com.sdui.platform.catalog;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Inserts a bundle in its OWN transaction, so a duplicate-key race with another instance
 * can never mark the caller's (journey start) transaction as rollback-only.
 */
@Component
public class ConfigBundleWriter {

    private final ConfigBundleRepository repo;

    public ConfigBundleWriter(ConfigBundleRepository repo) {
        this.repo = repo;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void ensure(String hash, String json) {
        if (!repo.existsById(hash)) {
            repo.saveAndFlush(new ConfigBundle(hash, json));
        }
    }
}

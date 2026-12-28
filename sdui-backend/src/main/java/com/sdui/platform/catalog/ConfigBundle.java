package com.sdui.platform.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** B1: an immutable snapshot of all screen JSON, keyed by the SHA-256 of its content. */
@Entity
@Table(name = "sdui_config_bundle")
public class ConfigBundle {

    @Id
    @Column(name = "hash", length = 64)
    private String hash;

    @Column(name = "content_json", nullable = false)
    private String contentJson;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ConfigBundle() {}

    public ConfigBundle(String hash, String contentJson) {
        this.hash = hash;
        this.contentJson = contentJson;
        this.createdAt = Instant.now();
    }

    public String getHash() { return hash; }
    public String getContentJson() { return contentJson; }
    public Instant getCreatedAt() { return createdAt; }
}

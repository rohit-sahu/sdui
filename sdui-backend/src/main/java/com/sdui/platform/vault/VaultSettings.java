package com.sdui.platform.vault;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Settings for the Vault connection (decision D-3: self-hosted HashiCorp Vault). Nothing here connects to anything. */
@Component
public class VaultSettings {

    private final boolean enabled;
    private final String addr;
    private final String token;
    private final String roleId;
    private final String secretId;
    private final String namespace;
    private final String kvMount;
    private final String stepKeysPath;
    private final String transitMount;
    private final String transitKey;
    private final int refreshSeconds;

    public VaultSettings(
            @Value("${sdui.vault.enabled:false}") boolean enabled,
            @Value("${sdui.vault.addr:http://localhost:8200}") String addr,
            @Value("${sdui.vault.token:}") String token,
            @Value("${sdui.vault.role-id:}") String roleId,
            @Value("${sdui.vault.secret-id:}") String secretId,
            @Value("${sdui.vault.namespace:}") String namespace,
            @Value("${sdui.vault.kv-mount:secret}") String kvMount,
            @Value("${sdui.vault.step-keys-path:sdui/step-token-keys}") String stepKeysPath,
            @Value("${sdui.vault.transit-mount:transit}") String transitMount,
            @Value("${sdui.vault.transit-key:sdui-data}") String transitKey,
            @Value("${sdui.vault.refresh-seconds:300}") int refreshSeconds) {
        this.enabled = enabled;
        this.addr = addr == null ? "" : addr.trim().replaceAll("/+$", "");
        this.token = token == null ? "" : token.trim();
        this.roleId = roleId == null ? "" : roleId.trim();
        this.secretId = secretId == null ? "" : secretId.trim();
        this.namespace = namespace == null ? "" : namespace.trim();
        this.kvMount = kvMount;
        this.stepKeysPath = stepKeysPath;
        this.transitMount = transitMount;
        this.transitKey = transitKey;
        this.refreshSeconds = refreshSeconds;
    }

    public boolean enabled() { return enabled; }
    public String addr() { return addr; }
    public String token() { return token; }
    public String roleId() { return roleId; }
    public String secretId() { return secretId; }
    public String namespace() { return namespace; }
    public String kvMount() { return kvMount; }
    public String stepKeysPath() { return stepKeysPath; }
    public String transitMount() { return transitMount; }
    public String transitKey() { return transitKey; }
    public int refreshSeconds() { return refreshSeconds; }

    /** AppRole is used when no static token is set. */
    public boolean usesAppRole() { return token.isBlank() && !roleId.isBlank() && !secretId.isBlank(); }
}

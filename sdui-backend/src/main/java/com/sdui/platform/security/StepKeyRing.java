package com.sdui.platform.security;

import com.sdui.platform.config.SduiProperties;
import com.sdui.platform.vault.VaultClient;
import com.sdui.platform.vault.VaultSettings;
import jakarta.annotation.PreDestroy;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * S8: the keys that sign step tokens, each with a key id (kid). Sign with the active key, verify with any listed key.
 * With Vault enabled the ring is read from KV (fields: active=<kid>, key_<kid>=<secret of 32+ characters>) and refreshed
 * periodically, so a rotation needs no restart. Without Vault a single key "k1" comes from sdui.security.step-token-secret.
 */
@Component
public class StepKeyRing {

    public record Snapshot(String activeKid, Map<String, byte[]> keys) {}

    private static final Logger log = LoggerFactory.getLogger(StepKeyRing.class);
    private static final Pattern KID = Pattern.compile("^[A-Za-z0-9]{1,16}$");
    private static final int MIN_SECRET_CHARS = 32;

    private volatile Snapshot snapshot;
    private ScheduledExecutorService refresher;

    @Autowired
    public StepKeyRing(VaultSettings settings, VaultClient vault, SduiProperties props) {
        if (settings.enabled()) {
            this.snapshot = load(vault, settings);
            int every = Math.max(30, settings.refreshSeconds());
            this.refresher = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "step-key-refresh");
                t.setDaemon(true);
                return t;
            });
            this.refresher.scheduleWithFixedDelay(() -> refresh(vault, settings), every, every, TimeUnit.SECONDS);
        } else {
            this.snapshot = single(props.security() == null ? null : props.security().stepTokenSecret());
        }
    }

    private StepKeyRing(Snapshot snapshot) {
        this.snapshot = snapshot;
    }

    public static StepKeyRing fixed(String secret) {
        return new StepKeyRing(single(secret));
    }

    public Snapshot snapshot() {
        return snapshot;
    }

    public void set(Snapshot s) {
        this.snapshot = s;
    }

    @PreDestroy
    public void stop() {
        if (refresher != null) {
            refresher.shutdownNow();
        }
    }

    private static Snapshot single(String secret) {
        if (secret == null || secret.length() < MIN_SECRET_CHARS) {
            throw new IllegalStateException("sdui.security.step-token-secret must be at least 32 characters");
        }
        return new Snapshot("k1", Map.of("k1", secret.getBytes(StandardCharsets.UTF_8)));
    }

    private static Snapshot load(VaultClient vault, VaultSettings s) {
        return parse(vault.kvRead(s.kvMount(), s.stepKeysPath()));
    }

    private void refresh(VaultClient vault, VaultSettings s) {
        try {
            this.snapshot = load(vault, s);
        } catch (RuntimeException e) {
            log.warn("Could not refresh the step-token keys from Vault, keeping the loaded ones: {}", e.getMessage());
        }
    }

    /** Fields of the Vault secret to a ring. Throws a clear message (never the secret itself) when the secret is unusable. */
    public static Snapshot parse(Map<String, String> fields) {
        String active = fields.get("active");
        if (active == null || !KID.matcher(active).matches()) {
            throw new IllegalStateException("Vault step-token keys: 'active' is missing or is not a valid key id");
        }
        Map<String, byte[]> keys = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : fields.entrySet()) {
            if (!e.getKey().startsWith("key_")) {
                continue;
            }
            String kid = e.getKey().substring(4);
            if (!KID.matcher(kid).matches()) {
                throw new IllegalStateException("Vault step-token keys: '" + kid + "' is not a valid key id");
            }
            if (e.getValue() == null || e.getValue().length() < MIN_SECRET_CHARS) {
                throw new IllegalStateException("Vault step-token keys: key '" + kid + "' is shorter than 32 characters");
            }
            keys.put(kid, e.getValue().getBytes(StandardCharsets.UTF_8));
        }
        if (!keys.containsKey(active)) {
            throw new IllegalStateException("Vault step-token keys: the active key '" + active + "' is not in the list");
        }
        return new Snapshot(active, Map.copyOf(keys));
    }
}

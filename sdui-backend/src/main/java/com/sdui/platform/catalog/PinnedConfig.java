package com.sdui.platform.catalog;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sdui.platform.config.SduiProperties;
import com.sdui.platform.journey.JourneyEntity;
import com.sdui.platform.json.Jn;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

/**
 * B1: a journey keeps seeing the screens it started with, even after a deploy changes the screen JSON.
 *
 * At journey start the current screen configuration is snapshotted into an immutable bundle, stored in the
 * database under the SHA-256 of its content, and the hash is stamped on the journey. Later requests read the
 * screen from that bundle. Journeys without a stamp (created before V2) use the live catalog.
 *
 * Not covered yet: product.json and routing variables (still live), BPMN (Flowable pins it itself),
 * DMN (see A2), clean-up of old bundles (see O4).
 */
@Component
public class PinnedConfig {

    private static final Pattern SHARED = Pattern.compile("shared/screens/([a-z][a-z0-9-]{0,63})\\.json$");
    private static final Pattern PRODUCT =
            Pattern.compile("products/([A-Z][A-Z0-9_]{1,63})/screens/([a-z][a-z0-9-]{0,63})\\.json$");

    private final ConfigCatalog catalog;
    private final ConfigBundleRepository bundles;
    private final ConfigBundleWriter writer;
    private final boolean cacheEnabled;
    private final PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
    private final Map<String, JsonNode> loaded = new ConcurrentHashMap<>();   // bundles are immutable, so caching is safe
    private volatile String cachedVersion;

    public PinnedConfig(ConfigCatalog catalog, ConfigBundleRepository bundles, ConfigBundleWriter writer,
                        SduiProperties props) {
        this.catalog = catalog;
        this.bundles = bundles;
        this.writer = writer;
        this.cacheEnabled = props.config() == null || props.config().cacheEnabled();
    }

    /** Hash of the configuration deployed right now. Publishes the bundle if it is new. */
    public String currentVersion() {
        String v = cachedVersion;
        if (cacheEnabled && v != null) {
            return v;
        }
        ObjectNode snapshot = snapshot();
        String json = snapshot.toString();
        String hash = sha256(json);
        if (!loaded.containsKey(hash)) {
            publish(hash, json);
            loaded.put(hash, snapshot);
        }
        cachedVersion = hash;
        return hash;
    }

    public JsonNode bundle(String hash) {
        JsonNode b = loaded.get(hash);
        if (b == null) {
            ConfigBundle row = bundles.findById(hash).orElseThrow(() -> new IllegalStateException(
                    "Config bundle " + hash + " is missing. Journeys pinned to it cannot be rendered."));
            try {
                b = Jn.MAPPER.readTree(row.getContentJson());
            } catch (JsonProcessingException e) {
                throw new IllegalStateException("Config bundle " + hash + " is corrupt", e);
            }
            loaded.put(hash, b);
        }
        return b;
    }

    /** Returns the shared tree. Callers must deepCopy() before modifying it (same contract as ConfigCatalog). */
    public JsonNode screen(JourneyEntity journey, String screenId) {
        String version = journey.getConfigVersion();
        if (version == null) {
            return catalog.screen(journey.getProductCode(), screenId);
        }
        JsonNode b = bundle(version);
        JsonNode s = b.path("products").path(journey.getProductCode()).path(screenId);
        if (s.isMissingNode()) {
            s = b.path("shared").path(screenId);
        }
        if (s.isMissingNode()) {
            return catalog.screen(journey.getProductCode(), screenId);   // throws UNKNOWN_SCREEN when it really is missing
        }
        return s;
    }

    private void publish(String hash, String json) {
        try {
            writer.ensure(hash, json);
        } catch (RuntimeException ex) {
            if (!bundles.existsById(hash)) {   // a concurrent instance may have inserted it first
                throw ex;
            }
        }
    }

    private ObjectNode snapshot() {
        Map<String, JsonNode> shared = new TreeMap<>();
        Map<String, Map<String, JsonNode>> products = new TreeMap<>();
        try {
            for (Resource r : resolver.getResources("classpath*:shared/screens/*.json")) {
                Matcher m = SHARED.matcher(r.getURL().toString());
                if (m.find()) {
                    shared.put(m.group(1), read(r));
                }
            }
            for (Resource r : resolver.getResources("classpath*:products/*/screens/*.json")) {
                Matcher m = PRODUCT.matcher(r.getURL().toString());
                if (m.find()) {
                    products.computeIfAbsent(m.group(1), k -> new TreeMap<>()).put(m.group(2), read(r));
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        ObjectNode out = Jn.MAPPER.createObjectNode();
        ObjectNode s = out.putObject("shared");
        shared.forEach((k, v) -> s.set(k, v));
        ObjectNode p = out.putObject("products");
        products.forEach((code, screens) -> {
            ObjectNode c = p.putObject(code);
            screens.forEach((k, v) -> c.set(k, v));
        });
        return out;   // sorted keys, so the same files always give the same hash
    }

    private static JsonNode read(Resource r) throws IOException {
        try (InputStream in = r.getInputStream()) {
            return Jn.MAPPER.readTree(in);
        }
    }

    private static String sha256(String s) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}

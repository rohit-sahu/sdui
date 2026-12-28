package com.sdui.platform.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.sdui.platform.api.ApiException;
import com.sdui.platform.config.SduiProperties;
import com.sdui.platform.json.Jn;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * Reads product, screen and data-source configuration from the classpath.
 * A product screen overrides the shared screen with the same id.
 * Ids are validated against strict patterns, so user input can never build a path outside these folders.
 */
@Component
public class ConfigCatalog {

    private static final Pattern PRODUCT_CODE = Pattern.compile("^[A-Z][A-Z0-9_]{1,63}$");
    private static final Pattern RESOURCE_ID = Pattern.compile("^[a-z][a-z0-9-]{0,63}$");

    private final boolean cacheEnabled;
    private final Map<String, JsonNode> cache = new ConcurrentHashMap<>();

    public ConfigCatalog(SduiProperties props) {
        this.cacheEnabled = props.config() == null || props.config().cacheEnabled();
    }

    public ProductDef product(String code) {
        if (code == null || !PRODUCT_CODE.matcher(code).matches()) {
            throw unknown("UNKNOWN_PRODUCT", "Unknown product");
        }
        JsonNode n = cached("product:" + code, () -> read("products/" + code + "/product.json"));
        if (n == null) {
            throw unknown("UNKNOWN_PRODUCT", "Unknown product");
        }
        return toProduct(n);
    }

    /** Returns the shared cached tree. Callers must deepCopy() before modifying it. */
    public JsonNode screen(String productCode, String screenId) {
        if (productCode == null || !PRODUCT_CODE.matcher(productCode).matches()
                || screenId == null || !RESOURCE_ID.matcher(screenId).matches()) {
            throw unknown("UNKNOWN_SCREEN", "Unknown screen");
        }
        JsonNode n = cached("screen:" + productCode + ":" + screenId, () -> {
            JsonNode own = read("products/" + productCode + "/screens/" + screenId + ".json");
            return own != null ? own : read("shared/screens/" + screenId + ".json");
        });
        if (n == null) {
            throw new IllegalStateException("No screen definition for formKey '" + screenId + "'");
        }
        return n;
    }

    public JsonNode dataSource(String ref) {
        if (ref == null || !RESOURCE_ID.matcher(ref).matches()) {
            throw unknown("UNKNOWN_DATASOURCE", "Unknown data source");
        }
        JsonNode n = cached("ds:" + ref, () -> read("datasources/" + ref + ".json"));
        if (n == null) {
            throw unknown("UNKNOWN_DATASOURCE", "Unknown data source");
        }
        return n;
    }

    public List<ProductDef> products() {
        try {
            List<ProductDef> out = new ArrayList<>();
            for (Resource r : new PathMatchingResourcePatternResolver().getResources("classpath*:products/*/product.json")) {
                try (InputStream in = r.getInputStream()) {
                    out.add(toProduct(Jn.MAPPER.readTree(in)));
                }
            }
            out.sort(Comparator.comparing(ProductDef::code));
            return out;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static ProductDef toProduct(JsonNode n) {
        return new ProductDef(n.path("code").asText(), n.path("name").asText(),
                n.path("processKey").asText(), n.get("routingVariables"));
    }

    private JsonNode cached(String key, Supplier<JsonNode> loader) {
        if (!cacheEnabled) {
            return loader.get();
        }
        return cache.computeIfAbsent(key, k -> loader.get());
    }

    private static JsonNode read(String path) {
        ClassPathResource r = new ClassPathResource(path);
        if (!r.exists()) {
            return null;
        }
        try (InputStream in = r.getInputStream()) {
            return Jn.MAPPER.readTree(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static ApiException unknown(String code, String message) {
        return new ApiException(HttpStatus.NOT_FOUND, code, message);
    }
}

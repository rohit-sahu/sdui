package com.sdui.platform.rules;

import com.fasterxml.jackson.databind.JsonNode;
import com.sdui.platform.json.Jn;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.LinkedHashSet;
import java.util.Set;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/** R2: the single list of validation rule names a screen may use. Loaded from sdui/known-rules.json. */
@Component
public class RuleRegistry {

    private final Set<String> validationRules;

    public RuleRegistry() {
        try (InputStream in = new ClassPathResource("sdui/known-rules.json").getInputStream()) {
            JsonNode n = Jn.MAPPER.readTree(in);
            Set<String> names = new LinkedHashSet<>();
            n.path("validationRules").forEach(x -> names.add(x.asText()));
            if (names.isEmpty()) {
                throw new IllegalStateException("sdui/known-rules.json has no validationRules");
            }
            this.validationRules = Set.copyOf(names);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public boolean isKnownValidationRule(String name) {
        return name != null && validationRules.contains(name);
    }

    public Set<String> validationRules() {
        return validationRules;
    }
}

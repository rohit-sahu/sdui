package com.sdui.platform.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.sdui.platform.json.Jn;
import com.sdui.platform.rules.RuleRegistry;
import com.sdui.platform.validation.AsyncValidator;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.flowable.bpmn.model.BpmnModel;
import org.flowable.bpmn.model.UserTask;
import org.flowable.engine.RepositoryService;
import org.flowable.engine.repository.ProcessDefinition;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

/**
 * B6/B17: checks the shipped configuration for mistakes that would otherwise show up as a confusing runtime error.
 * Used at startup (ConfigStartupValidator) and in tests. Returns human-readable problems; empty = fine.
 * Not covered yet: DMN input names, JsonLogic operator names inside rules.
 */
@Component
public class ConfigChecker {

    private final ConfigCatalog catalog;
    private final RepositoryService repository;
    private final Map<String, AsyncValidator> asyncValidators;
    private final RuleRegistry rules;

    public ConfigChecker(ConfigCatalog catalog, RepositoryService repository,
                         Map<String, AsyncValidator> asyncValidators, RuleRegistry rules) {
        this.catalog = catalog;
        this.repository = repository;
        this.asyncValidators = asyncValidators;
        this.rules = rules;
    }

    public List<String> check() {
        List<String> problems = new ArrayList<>();
        for (ProductDef p : catalog.products()) {
            problems.addAll(checkProduct(p));
        }
        try {
            PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
            for (String pattern : List.of("classpath*:shared/screens/*.json", "classpath*:products/*/screens/*.json")) {
                for (Resource r : resolver.getResources(pattern)) {
                    JsonNode screen;
                    try (InputStream in = r.getInputStream()) {
                        screen = Jn.MAPPER.readTree(in);
                    }
                    problems.addAll(checkScreen(label(r), screen));
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return problems;
    }

    /** The process exists and every user task formKey resolves to a product or shared screen. */
    public List<String> checkProduct(ProductDef p) {
        List<String> problems = new ArrayList<>();
        String where = "product " + p.code();
        if (p.processKey() == null || p.processKey().isBlank()) {
            problems.add(where + ": processKey is missing");
            return problems;
        }
        ProcessDefinition def = repository.createProcessDefinitionQuery()
                .processDefinitionKey(p.processKey()).latestVersion().singleResult();
        if (def == null) {
            problems.add(where + ": no deployed process with key '" + p.processKey() + "'");
            return problems;
        }
        BpmnModel model = repository.getBpmnModel(def.getId());
        for (UserTask t : model.getMainProcess().findFlowElementsOfType(UserTask.class)) {
            String formKey = t.getFormKey();
            if (formKey == null || formKey.isBlank()) {
                problems.add(where + ": user task '" + t.getId() + "' has no formKey");
                continue;
            }
            try {
                catalog.screen(p.code(), formKey);
            } catch (RuntimeException e) {
                problems.add(where + ": no screen for formKey '" + formKey + "' (task '" + t.getId() + "')");
            }
        }
        return problems;
    }

    /** Rule names, async validator beans, data-source refs and unique action ids of one screen. */
    public List<String> checkScreen(String where, JsonNode screen) {
        List<String> problems = new ArrayList<>();
        Set<String> actionIds = new HashSet<>();
        for (JsonNode a : screen.path("actions")) {
            String id = a.path("id").asText("");
            if (!id.isEmpty() && !actionIds.add(id)) {
                problems.add(where + ": duplicate action id '" + id + "'");
            }
        }
        walk(screen.path("sections"), where, problems);
        return problems;
    }

    private void walk(JsonNode defs, String where, List<String> problems) {
        for (JsonNode d : defs) {
            String id = d.path("id").asText("?");
            for (JsonNode r : d.path("validations")) {
                String name = r.path("rule").asText("");
                if (!rules.isKnownValidationRule(name)) {
                    problems.add(where + ": component '" + id + "' uses unknown validation rule '" + name + "'");
                } else if ("async".equals(name) && !asyncValidators.containsKey(r.path("ref").asText(""))) {
                    problems.add(where + ": component '" + id + "' uses async validator '"
                            + r.path("ref").asText("") + "' but no such bean exists");
                }
            }
            JsonNode ds = d.path("dataSource");
            if ("api".equals(ds.path("type").asText())) {
                try {
                    catalog.dataSource(ds.path("ref").asText(null));
                } catch (RuntimeException e) {
                    problems.add(where + ": component '" + id + "' uses unknown data source '"
                            + ds.path("ref").asText("") + "'");
                }
            }
            walk(d.path("components"), where, problems);
        }
    }

    private static String label(Resource r) throws IOException {
        String url = r.getURL().toString();
        int i = Math.max(url.lastIndexOf("shared/screens/"), url.lastIndexOf("products/"));
        return i >= 0 ? url.substring(i) : url;
    }
}

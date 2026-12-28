package com.sdui.platform.data;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.sdui.platform.catalog.ConfigCatalog;
import com.sdui.platform.json.Jn;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * Serves option lists from datasources/{ref}.json. "filterBy" makes a list dependent (country -> states).
 * Swap this for real lookups (database, reference-data service) without changing any screen JSON.
 */
@Service
public class DataSourceService {

    private final ConfigCatalog catalog;

    public DataSourceService(ConfigCatalog catalog) {
        this.catalog = catalog;
    }

    public ArrayNode options(String ref, Map<String, String> params) {
        JsonNode ds = catalog.dataSource(ref);
        String filterBy = ds.path("filterBy").asText(null);
        ArrayNode out = Jn.MAPPER.createArrayNode();
        for (JsonNode option : ds.path("options")) {
            if (filterBy != null) {
                String wanted = params.get(filterBy);
                if (wanted == null || !wanted.equals(option.path(filterBy).asText())) {
                    continue;
                }
            }
            out.add(option);
        }
        return out;
    }
}

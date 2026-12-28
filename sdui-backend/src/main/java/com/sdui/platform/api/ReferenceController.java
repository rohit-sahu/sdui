package com.sdui.platform.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.sdui.platform.api.Dto.ProductInfo;
import com.sdui.platform.catalog.ConfigCatalog;
import com.sdui.platform.data.DataSourceService;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class ReferenceController {

    private final DataSourceService dataSources;
    private final ConfigCatalog catalog;

    public ReferenceController(DataSourceService dataSources, ConfigCatalog catalog) {
        this.dataSources = dataSources;
        this.catalog = catalog;
    }

    /** Option lists for dropdowns. Query params feed dependent lists, for example /datasources/states?country=IN */
    @GetMapping("/datasources/{ref}")
    public ResponseEntity<JsonNode> options(@PathVariable("ref") String ref, @RequestParam Map<String, String> params) {
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic())
                .body(dataSources.options(ref, params));
    }

    @GetMapping("/products")
    public List<ProductInfo> products() {
        return catalog.products().stream().map(p -> new ProductInfo(p.code(), p.name())).toList();
    }
}

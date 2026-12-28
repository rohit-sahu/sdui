package com.sdui.platform.config;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "sdui")
public record SduiProperties(Security security, Config config, Uploads uploads, Cors cors) {

    public record Security(String stepTokenSecret, Duration stepTokenTtl) {}

    public record Config(boolean cacheEnabled) {}

    public record Uploads(String dir, long maxBytes, List<String> allowedTypes) {}

    public record Cors(List<String> allowedOrigins) {}
}

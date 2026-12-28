package com.sdui.platform.security;

import java.net.URI;
import java.util.Arrays;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * S1: outside development the token issuer must be set, and tokens must not travel over plain http to a remote host.
 * http://localhost is allowed so the full stack can be tried on one machine (a warning is logged).
 */
@Component
public class AuthGuard {

    private static final Logger log = LoggerFactory.getLogger(AuthGuard.class);
    private static final Set<String> NON_DEV_PROFILES = Set.of("deployed", "stage", "prod");
    private static final Set<String> LOCAL_HOSTS = Set.of("localhost", "127.0.0.1");

    public AuthGuard(@Value("${sdui.auth.issuer-uri:}") String issuer, Environment env) {
        boolean nonDev = Arrays.stream(env.getActiveProfiles()).anyMatch(NON_DEV_PROFILES::contains);
        if (!nonDev) {
            return;
        }
        if (issuer == null || issuer.isBlank()) {
            throw new IllegalStateException("sdui.auth.issuer-uri is not set. Set SDUI_OIDC_ISSUER_URI to the Keycloak realm URL.");
        }
        URI uri;
        try {
            uri = URI.create(issuer);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("sdui.auth.issuer-uri is not a valid URL: " + issuer, e);
        }
        boolean https = "https".equalsIgnoreCase(uri.getScheme());
        boolean local = uri.getHost() != null && LOCAL_HOSTS.contains(uri.getHost().toLowerCase());
        if (!https && !local) {
            throw new IllegalStateException("sdui.auth.issuer-uri must use https outside development (got " + issuer + ").");
        }
        if (!https) {
            log.warn("The token issuer {} uses plain http. This is only acceptable for a local trial of the full stack.", issuer);
        }
    }
}

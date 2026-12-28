package com.sdui.platform.security;

import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * S1/S2/V7: one explicit security chain. Nothing is secured by accident and nothing is open by accident.
 *
 * - Journey endpoints need a valid access token (OIDC, issued by Keycloak). Ownership is checked in JourneyStore.requireOwned.
 * - Reference data (/products, /datasources) and health stay public. Move them into the authenticated block if they become confidential.
 * - Any other path is denied.
 * - CSRF protection is off on purpose: the API is stateless, uses bearer tokens in a header and sets no cookies.
 *   Revisit this if cookies are ever used for authentication.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .cors(Customizer.withDefaults())
                .authorizeHttpRequests(a -> a
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/products", "/api/v1/datasources/**").permitAll()
                        .requestMatchers("/error").permitAll()
                        .requestMatchers("/api/v1/journeys", "/api/v1/journeys/**").authenticated()
                        .anyRequest().denyAll())
                .oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults()));
        return http.build();
    }

    /**
     * Validates signature (keys from the JWKS endpoint, fetched on first use, not at startup), issuer, expiry and audience.
     * jwk-set-uri defaults to the Keycloak path under the issuer. Set sdui.auth.jwk-set-uri when the backend must reach
     * Keycloak by another address than browsers use (for example a container network name).
     */
    @Bean
    JwtDecoder jwtDecoder(@Value("${sdui.auth.issuer-uri}") String issuer,
                          @Value("${sdui.auth.jwk-set-uri:}") String jwkSetUri,
                          @Value("${sdui.auth.audience:}") String audience) {
        String jwks = jwkSetUri.isBlank()
                ? issuer.replaceAll("/+$", "") + "/protocol/openid-connect/certs"
                : jwkSetUri;
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwks).build();
        List<OAuth2TokenValidator<Jwt>> validators = new ArrayList<>();
        validators.add(JwtValidators.createDefaultWithIssuer(issuer));
        if (!audience.isBlank()) {
            validators.add(new JwtClaimValidator<List<String>>("aud", aud -> aud != null && aud.contains(audience)));
        }
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(validators));
        return decoder;
    }
}

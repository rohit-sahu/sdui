package com.sdui.platform.vault;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sdui.platform.json.Jn;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Minimal Vault HTTP client (JDK HttpClient, no extra dependency): KV v2 read, Transit data key and Transit decrypt.
 * Auth: a static token, or AppRole (logs in again when the token is about to expire or Vault answers 401/403).
 * Error messages never contain tokens or secret values.
 */
@Component
public class VaultClient {

    public record DataKey(String plaintextBase64, String ciphertext) {}

    private final VaultSettings settings;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private String token;                       // guarded by this
    private Instant tokenExpires = Instant.EPOCH;

    public VaultClient(VaultSettings settings) {
        this.settings = settings;
    }

    /** All fields of a KV v2 secret as text. */
    public Map<String, String> kvRead(String mount, String path) {
        JsonNode data = call("GET", mount + "/data/" + path, null).path("data").path("data");
        if (!data.isObject()) {
            throw new IllegalStateException("Vault secret " + mount + "/" + path + " has no data");
        }
        Map<String, String> out = new LinkedHashMap<>();
        data.properties().forEach(e -> out.put(e.getKey(), e.getValue().asText()));
        return out;
    }

    /** A new 256-bit data key: the plaintext (base64) and the same key wrapped by the Transit key. */
    public DataKey transitDataKey(String mount, String key) {
        JsonNode d = call("POST", mount + "/datakey/plaintext/" + key, "{\"bits\":256}").path("data");
        String plain = d.path("plaintext").asText("");
        String cipher = d.path("ciphertext").asText("");
        if (plain.isEmpty() || cipher.isEmpty()) {
            throw new IllegalStateException("Vault returned no data key");
        }
        return new DataKey(plain, cipher);
    }

    /** Unwraps a key that Transit wrapped. */
    public byte[] transitDecrypt(String mount, String key, String ciphertext) {
        ObjectNode body = Jn.MAPPER.createObjectNode().put("ciphertext", ciphertext);
        String plain = call("POST", mount + "/decrypt/" + key, body.toString()).path("data").path("plaintext").asText("");
        if (plain.isEmpty()) {
            throw new IllegalStateException("Vault returned no plaintext");
        }
        return Base64.getDecoder().decode(plain);
    }

    private JsonNode call(String method, String apiPath, String body) {
        for (int attempt = 0; ; attempt++) {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(settings.addr() + "/v1/" + apiPath))
                    .timeout(Duration.ofSeconds(5)).header("Accept", "application/json").header("X-Vault-Token", token());
            if (!settings.namespace().isBlank()) {
                b.header("X-Vault-Namespace", settings.namespace());
            }
            if (body == null) {
                b.method(method, HttpRequest.BodyPublishers.noBody());
            } else {
                b.header("Content-Type", "application/json").method(method, HttpRequest.BodyPublishers.ofString(body));
            }
            HttpResponse<String> r = send(b.build());
            if ((r.statusCode() == 403 || r.statusCode() == 401) && attempt == 0 && settings.usesAppRole()) {
                forgetToken();
                continue;
            }
            return parse(r, method + " " + apiPath);
        }
    }

    private synchronized String token() {
        if (!settings.token().isBlank()) {
            return settings.token();
        }
        if (!settings.usesAppRole()) {
            throw new IllegalStateException("Vault is enabled but neither VAULT_TOKEN nor VAULT_ROLE_ID and VAULT_SECRET_ID are set");
        }
        if (token == null || Instant.now().isAfter(tokenExpires)) {
            login();
        }
        return token;
    }

    private synchronized void forgetToken() {
        token = null;
    }

    private void login() {
        ObjectNode body = Jn.MAPPER.createObjectNode().put("role_id", settings.roleId()).put("secret_id", settings.secretId());
        HttpRequest req = HttpRequest.newBuilder(URI.create(settings.addr() + "/v1/auth/approle/login"))
                .timeout(Duration.ofSeconds(5)).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
        JsonNode auth = parse(send(req), "AppRole login").path("auth");
        String t = auth.path("client_token").asText("");
        if (t.isEmpty()) {
            throw new IllegalStateException("Vault AppRole login returned no token");
        }
        long lease = auth.path("lease_duration").asLong(3600);
        token = t;
        tokenExpires = Instant.now().plusSeconds((long) ((lease <= 0 ? 3600 : lease) * 0.8));
    }

    private HttpResponse<String> send(HttpRequest req) {
        try {
            return http.send(req, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new IllegalStateException("Vault is not reachable at " + settings.addr() + ": " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while calling Vault", e);
        }
    }

    private static JsonNode parse(HttpResponse<String> r, String what) {
        if (r.statusCode() / 100 != 2) {
            String b = r.body() == null ? "" : r.body();
            throw new IllegalStateException("Vault " + what + " failed with HTTP " + r.statusCode() + " "
                    + b.substring(0, Math.min(b.length(), 200)));
        }
        try {
            return r.body() == null || r.body().isBlank() ? Jn.MAPPER.createObjectNode() : Jn.MAPPER.readTree(r.body());
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Vault " + what + " returned invalid JSON", e);
        }
    }
}

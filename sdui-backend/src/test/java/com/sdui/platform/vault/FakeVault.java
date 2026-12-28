package com.sdui.platform.vault;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sdui.platform.json.Jn;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A tiny stand-in for Vault, for tests only: AppRole login (role "role", secret "secret"), KV v2 read, Transit datakey and decrypt.
 * "Wrapping" is just a prefix, so it is NOT secure. It only has to behave like Vault from the client's point of view.
 */
public final class FakeVault {

    public final Map<String, String> kv = new ConcurrentHashMap<>();
    private final AtomicInteger logins = new AtomicInteger();
    private final HttpServer server;
    private final ExecutorService pool = Executors.newCachedThreadPool();
    private volatile String acceptedToken;

    private FakeVault(String token) throws IOException {
        this.acceptedToken = token;
        kv.put("active", "k1");
        kv.put("key_k1", "0123456789abcdef0123456789abcdef0123456789abcdef");
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/v1/", this::handle);
        server.setExecutor(pool);
        server.start();
    }

    public static FakeVault start(String token) {
        try {
            return new FakeVault(token);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public String url() { return "http://127.0.0.1:" + server.getAddress().getPort(); }
    public int logins() { return logins.get(); }
    public void stop() { server.stop(0); pool.shutdownNow(); }

    /** The token the client holds stops working (it has to log in again). */
    public void expireToken() { acceptedToken = "expired-" + UUID.randomUUID(); }

    public VaultSettings settings(boolean enabled, String token, String roleId, String secretId) {
        return new VaultSettings(enabled, url(), token, roleId, secretId, "", "secret", "sdui/step-token-keys", "transit", "sdui-data", 300);
    }

    private void handle(HttpExchange ex) throws IOException {
        try {
            String path = ex.getRequestURI().getPath().substring("/v1/".length());
            String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            if (path.equals("auth/approle/login")) {
                JsonNode in = Jn.MAPPER.readTree(body);
                if (!"role".equals(in.path("role_id").asText()) || !"secret".equals(in.path("secret_id").asText())) {
                    reply(ex, 400, "{\"errors\":[\"invalid role or secret ID\"]}");
                    return;
                }
                logins.incrementAndGet();
                acceptedToken = "approle-" + UUID.randomUUID();
                reply(ex, 200, "{\"auth\":{\"client_token\":\"" + acceptedToken + "\",\"lease_duration\":3600}}");
                return;
            }
            String t = ex.getRequestHeaders().getFirst("X-Vault-Token");
            if (t == null || !t.equals(acceptedToken)) {
                reply(ex, 403, "{\"errors\":[\"permission denied\"]}");
                return;
            }
            if (path.equals("secret/data/sdui/step-token-keys") && ex.getRequestMethod().equals("GET")) {
                ObjectNode data = Jn.MAPPER.createObjectNode();
                kv.forEach((k, v) -> data.put(k, v));
                ObjectNode root = Jn.MAPPER.createObjectNode();
                root.putObject("data").set("data", data);
                reply(ex, 200, root.toString());
            } else if (path.equals("transit/datakey/plaintext/sdui-data")) {
                byte[] key = new byte[32];
                new SecureRandom().nextBytes(key);
                String plain = Base64.getEncoder().encodeToString(key);
                reply(ex, 200, "{\"data\":{\"plaintext\":\"" + plain + "\",\"ciphertext\":\"vault:v1:" + plain + "\"}}");
            } else if (path.equals("transit/decrypt/sdui-data")) {
                String ct = Jn.MAPPER.readTree(body).path("ciphertext").asText("");
                if (!ct.startsWith("vault:v1:")) {
                    reply(ex, 400, "{\"errors\":[\"invalid ciphertext\"]}");
                    return;
                }
                reply(ex, 200, "{\"data\":{\"plaintext\":\"" + ct.substring("vault:v1:".length()) + "\"}}");
            } else {
                reply(ex, 404, "{\"errors\":[]}");
            }
        } catch (RuntimeException e) {
            reply(ex, 500, "{\"errors\":[\"fake vault failure\"]}");
        }
    }

    private static void reply(HttpExchange ex, int status, String json) throws IOException {
        byte[] b = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json");
        ex.sendResponseHeaders(status, b.length);
        ex.getResponseBody().write(b);
        ex.close();
    }
}

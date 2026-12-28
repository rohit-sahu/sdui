package com.sdui.platform.vault;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * S5: envelope encryption. Stored form: enc:v1:&#60;keyId&#62;:&#60;base64url(iv + AES-GCM ciphertext)&#62;.
 * Data keys live in sdui_data_key, wrapped by Vault Transit, and are unwrapped once into memory. A Vault outage after start
 * does not stop reads or writes. Keys load lazily on first use, so the database is ready by then.
 * Vault disabled: text passes through unchanged. Text without the prefix is legacy plain text and is returned as it is.
 * Not built: rotating the data key, re-encrypting old rows, binding the ciphertext to the row (no AAD).
 */
@Component
public class DataCipher {

    static final String PREFIX = "enc:v1:";
    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder D64 = Base64.getUrlDecoder();

    private record Keys(String activeId, Map<String, SecretKey> byId) {}
    private record Row(String id, String wrapped) {}

    private final VaultSettings settings;
    private final VaultClient vault;
    private final JdbcTemplate jdbc;
    private final SecureRandom random = new SecureRandom();
    private volatile Keys keys;

    public DataCipher(VaultSettings settings, VaultClient vault, JdbcTemplate jdbc) {
        this.settings = settings;
        this.vault = vault;
        this.jdbc = jdbc;
    }

    public String encrypt(String plain) {
        if (plain == null || !settings.enabled()) {
            return plain;
        }
        Keys k = keys(false);
        try {
            byte[] iv = new byte[12];
            random.nextBytes(iv);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, k.byId().get(k.activeId()), new GCMParameterSpec(128, iv));
            byte[] ct = c.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] out = new byte[iv.length + ct.length];
            System.arraycopy(iv, 0, out, 0, iv.length);
            System.arraycopy(ct, 0, out, iv.length, ct.length);
            return PREFIX + k.activeId() + ":" + B64.encodeToString(out);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Cannot encrypt journey data", e);
        }
    }

    public String decrypt(String stored) {
        if (stored == null || !stored.startsWith(PREFIX)) {
            return stored;
        }
        if (!settings.enabled()) {
            throw new IllegalStateException("Stored data is encrypted but Vault is not enabled, so it cannot be read");
        }
        String rest = stored.substring(PREFIX.length());
        int colon = rest.indexOf(':');
        if (colon < 1) {
            throw new IllegalStateException("Stored data has an invalid encryption header");
        }
        String id = rest.substring(0, colon);
        SecretKey key = keys(false).byId().get(id);
        if (key == null) {
            key = keys(true).byId().get(id);   // another instance may have created the key after this one loaded its keys
        }
        if (key == null) {
            throw new IllegalStateException("Unknown data key " + id);
        }
        try {
            byte[] raw = D64.decode(rest.substring(colon + 1));
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, raw, 0, 12));
            return new String(c.doFinal(raw, 12, raw.length - 12), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException("Cannot decrypt journey data (wrong key or damaged data)", e);
        }
    }

    private Keys keys(boolean reload) {
        Keys k = keys;
        if (k != null && !reload) {
            return k;
        }
        synchronized (this) {
            if (keys != null && !reload) {
                return keys;
            }
            keys = load();
            return keys;
        }
    }

    private Keys load() {
        List<Row> rows = rows();
        if (rows.isEmpty()) {
            VaultClient.DataKey dk = vault.transitDataKey(settings.transitMount(), settings.transitKey());
            jdbc.update("insert into sdui_data_key (id, wrapped_key, created_at) values (?, ?, ?)",
                    String.format("%016x", random.nextLong()), dk.ciphertext(), Timestamp.from(Instant.now()));
            rows = rows();
        }
        Map<String, SecretKey> known = keys == null ? Map.of() : keys.byId();
        Map<String, SecretKey> byId = new LinkedHashMap<>();
        for (Row r : rows) {
            SecretKey key = known.get(r.id());
            if (key == null) {
                byte[] raw = vault.transitDecrypt(settings.transitMount(), settings.transitKey(), r.wrapped());
                if (raw.length != 16 && raw.length != 24 && raw.length != 32) {
                    throw new IllegalStateException("Data key " + r.id() + " has an unusable length");
                }
                key = new SecretKeySpec(raw, "AES");
            }
            byId.put(r.id(), key);
        }
        return new Keys(rows.get(rows.size() - 1).id(), byId);
    }

    private List<Row> rows() {
        return jdbc.query("select id, wrapped_key from sdui_data_key order by created_at, id",
                (rs, n) -> new Row(rs.getString(1), rs.getString(2)));
    }
}

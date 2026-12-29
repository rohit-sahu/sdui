package com.sdui.platform.vault;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

class DataCipherTest {

    private FakeVault vault;
    private JdbcTemplate jdbc;

    @BeforeEach
    void up() {
        vault = FakeVault.start("t");
        jdbc = new JdbcTemplate(new SingleConnectionDataSource("jdbc:h2:mem:cipher" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "", true));
        jdbc.execute("create table sdui_data_key (id varchar(32) primary key, wrapped_key text not null, created_at timestamp with time zone not null)");
    }

    @AfterEach
    void down() { vault.stop(); }

    private DataCipher cipher(boolean enabled) {
        VaultSettings s = vault.settings(enabled, "t", "", "");
        return new DataCipher(s, new VaultClient(s), jdbc);
    }

    @Test
    void encryptsAndDecryptsAndHidesThePlainText() {
        DataCipher c = cipher(true);
        String stored = c.encrypt("{\"pan\":\"ABCDE1234F\"}");
        assertTrue(stored.startsWith("enc:v1:"));
        assertFalse(stored.contains("ABCDE"));
        assertEquals("{\"pan\":\"ABCDE1234F\"}", c.decrypt(stored));
    }

    @Test
    void theSameTextEncryptsDifferentlyEachTime() {
        DataCipher c = cipher(true);
        assertNotEquals(c.encrypt("same"), c.encrypt("same"));
    }

    @Test
    void aSecondInstanceReadsWhatTheFirstWrote() {
        String stored = cipher(true).encrypt("hello");
        assertEquals("hello", cipher(true).decrypt(stored));
        assertEquals(1, jdbc.queryForObject("select count(*) from sdui_data_key", Integer.class), "one key is shared");
    }

    @Test
    void legacyPlainTextPassesThrough() {
        assertEquals("{\"a\":1}", cipher(true).decrypt("{\"a\":1}"));
        assertEquals(null, cipher(true).decrypt(null));
    }

    @Test
    void aKeyCreatedByAnotherInstanceLaterIsFoundByReloading() {
        DataCipher first = cipher(true);
        first.encrypt("warm up");                       // loads key 1 into this instance
        VaultSettings s = vault.settings(true, "t", "", "");
        VaultClient.DataKey dk = new VaultClient(s).transitDataKey("transit", "sdui-data");
        jdbc.update("insert into sdui_data_key (id, wrapped_key, created_at) values (?, ?, ?)",
                "newerkey", dk.ciphertext(), Timestamp.from(Instant.now().plusSeconds(60)));
        String stored = cipher(true).encrypt("written with the newer key");
        assertTrue(stored.startsWith("enc:v1:newerkey:"));
        assertEquals("written with the newer key", first.decrypt(stored));
    }

    @Test
    void withoutVaultTextPassesThroughButEncryptedDataIsNotReadable() {
        DataCipher off = cipher(false);
        assertEquals("plain", off.encrypt("plain"));
        String stored = cipher(true).encrypt("secret");
        assertThrows(IllegalStateException.class, () -> off.decrypt(stored));
    }

    @Test
    void damagedDataIsRejected() {
        DataCipher c = cipher(true);
        String stored = c.encrypt("hello");
        String damaged = stored.substring(0, stored.length() - 2) + (stored.endsWith("AA") ? "BB" : "AA");
        assertThrows(IllegalStateException.class, () -> c.decrypt(damaged));
    }
}

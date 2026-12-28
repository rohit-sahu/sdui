package com.sdui.platform.vault;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Base64;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class VaultClientTest {

    private FakeVault vault;

    @BeforeEach void up() { vault = FakeVault.start("static-token"); }
    @AfterEach void down() { vault.stop(); }

    private VaultClient client(String token, String roleId, String secretId) {
        return new VaultClient(vault.settings(true, token, roleId, secretId));
    }

    @Test
    void readsAKvSecretWithAStaticToken() {
        var fields = client("static-token", "", "").kvRead("secret", "sdui/step-token-keys");
        assertEquals("k1", fields.get("active"));
        assertTrue(fields.get("key_k1").length() >= 32);
    }

    @Test
    void aWrongTokenFailsWithTheHttpStatus() {
        var e = assertThrows(IllegalStateException.class, () -> client("wrong", "", "").kvRead("secret", "sdui/step-token-keys"));
        assertTrue(e.getMessage().contains("HTTP 403"), e.getMessage());
    }

    @Test
    void appRoleLogsInAndLogsInAgainWhenTheTokenStopsWorking() {
        VaultClient c = client("", "role", "secret");
        c.kvRead("secret", "sdui/step-token-keys");
        assertEquals(1, vault.logins());
        c.kvRead("secret", "sdui/step-token-keys");
        assertEquals(1, vault.logins(), "the token is reused");
        vault.expireToken();
        c.kvRead("secret", "sdui/step-token-keys");
        assertEquals(2, vault.logins());
    }

    @Test
    void aBadAppRoleSecretFails() {
        assertThrows(IllegalStateException.class, () -> client("", "role", "nope").kvRead("secret", "sdui/step-token-keys"));
    }

    @Test
    void noCredentialsFailWithAClearMessage() {
        var e = assertThrows(IllegalStateException.class, () -> client("", "", "").kvRead("secret", "x"));
        assertTrue(e.getMessage().contains("VAULT_TOKEN"));
    }

    @Test
    void aDataKeyCanBeUnwrapped() {
        VaultClient c = client("static-token", "", "");
        VaultClient.DataKey dk = c.transitDataKey("transit", "sdui-data");
        assertArrayEquals(Base64.getDecoder().decode(dk.plaintextBase64()), c.transitDecrypt("transit", "sdui-data", dk.ciphertext()));
    }

    @Test
    void anUnreachableVaultFails() {
        VaultClient c = client("static-token", "", "");
        vault.stop();
        assertThrows(IllegalStateException.class, () -> c.kvRead("secret", "sdui/step-token-keys"));
    }
}

package com.sdui.platform.vault;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sdui.platform.json.Jn;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** S5/S8 end to end with a fake Vault: step-token keys come from Vault and journey data is encrypted in the database. */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {"sdui.uploads.dir=target/test-uploads", "sdui.config.cache-enabled=false",
        "sdui.vault.enabled=true", "sdui.vault.token=test-token"})
class VaultEncryptionIntegrationTest {

    private static final FakeVault VAULT = FakeVault.start("test-token");

    @DynamicPropertySource
    static void vault(DynamicPropertyRegistry r) {
        r.add("sdui.vault.addr", VAULT::url);
    }

    @AfterAll
    static void stop() { VAULT.stop(); }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    @Test
    void journeyDataIsEncryptedAtRestAndStillWorks() throws Exception {
        String body = mvc.perform(post("/api/v1/journeys").contentType(MediaType.APPLICATION_JSON).content("{\"productCode\":\"PERSONAL_LOAN\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String id = Jn.MAPPER.readTree(body).at("/journey/id").asText();
        assertTrue(Jn.MAPPER.readTree(body).at("/screen/stepToken").asText().startsWith("k1."), "signed with the Vault key k1");

        mvc.perform(put("/api/v1/journeys/" + id + "/draft").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"data\":{\"applicant\":{\"fullName\":\"Asha Rao\"}}}"))
                .andExpect(status().isNoContent());

        String stored = jdbc.queryForObject("select data_json from sdui_journey where id = ?", String.class, id);
        assertTrue(stored.startsWith("enc:v1:"), "data_json must be encrypted, was: " + stored.substring(0, Math.min(20, stored.length())));
        assertFalse(stored.contains("Asha"));

        String current = mvc.perform(get("/api/v1/journeys/" + id + "/current")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(current.contains("Asha Rao"), "the saved value must come back decrypted");
    }
}

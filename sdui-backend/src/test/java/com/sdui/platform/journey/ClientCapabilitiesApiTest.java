package com.sdui.platform.journey;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** F1 end to end: the shipped first screen has an optional alert and a required file field. */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {"sdui.uploads.dir=target/test-uploads", "sdui.config.cache-enabled=false"})
class ClientCapabilitiesApiTest {

    private static final String ALL = "text,email,password,phone,number,currency,masked,textarea,otp,dropdown,multiselect,"
            + "radio,checkbox,checkboxGroup,toggle,slider,date,time,datetime,file,hidden,heading,paragraph,richText,alert,"
            + "divider,image,summary,section,card,grid,tabs,accordion,repeater";

    @Autowired MockMvc mvc;

    private String start(String capabilities) throws Exception {
        var rb = post("/api/v1/journeys").contentType(MediaType.APPLICATION_JSON).content("{\"productCode\":\"PERSONAL_LOAN\"}");
        if (capabilities != null) {
            rb = rb.header("X-SDUI-Capabilities", capabilities);
        }
        return mvc.perform(rb).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void withoutTheHeaderTheScreenIsComplete() throws Exception {
        assertTrue(start(null).contains("\"type\":\"alert\""));
    }

    @Test
    void anOptionalComponentTheClientCannotRenderIsRemoved() throws Exception {
        String body = start(ALL.replace("alert,", "").replace(",alert", ""));
        assertFalse(body.contains("\"type\":\"alert\""), "the alert should have been removed");
        assertTrue(body.contains("\"type\":\"dropdown\""), "known components must stay");
    }

    @Test
    void aRequiredComponentTheClientCannotRenderBlocks() throws Exception {
        String withoutFile = ALL.replace("file,", "");
        mvc.perform(post("/api/v1/journeys").contentType(MediaType.APPLICATION_JSON)
                        .header("X-SDUI-Capabilities", withoutFile)
                        .content("{\"productCode\":\"PERSONAL_LOAN\"}"))
                .andExpect(status().is(426))
                .andExpect(jsonPath("$.code").value("CLIENT_UPDATE_REQUIRED"));
    }
}

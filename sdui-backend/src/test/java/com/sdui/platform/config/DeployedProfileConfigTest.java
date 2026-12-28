package com.sdui.platform.config;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

/** O11: the stage/prod profile group points at "deployed", so that file must be on the classpath. */
class DeployedProfileConfigTest {

    @Test
    void deployedProfileFileIsOnTheClasspath() {
        assertTrue(new ClassPathResource("application-deployed.yml").exists(),
                "application-deployed.yml must live in src/main/resources, or profiles stage/prod load nothing");
    }
}

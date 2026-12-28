package com.sdui.platform;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class SduiBackendApplication {
    public static void main(String[] args) {
        SpringApplication.run(SduiBackendApplication.class, args);
    }
}

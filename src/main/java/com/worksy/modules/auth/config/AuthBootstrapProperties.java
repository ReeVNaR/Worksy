package com.worksy.modules.auth.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for seeding default roles and an optional initial admin account.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "app.security.bootstrap")
public class AuthBootstrapProperties {

    private boolean enabled = true;
    private String adminEmail;
    private String adminPassword;
}

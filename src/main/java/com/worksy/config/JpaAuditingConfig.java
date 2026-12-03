package com.worksy.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * Enables JPA auditing independently of the main application class so web-slice
 * tests do not require a JPA metamodel bean.
 */
@Configuration
@EnableJpaAuditing
public class JpaAuditingConfig {
}

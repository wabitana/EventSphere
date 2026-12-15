package com.eventsphere.eventsphere.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * Enables JPA auditing in an isolated configuration class so WebMvc slice tests stay decoupled from JPA.
 */
@Configuration
@EnableJpaAuditing
public class JpaAuditingConfig {
}

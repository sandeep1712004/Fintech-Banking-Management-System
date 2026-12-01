package com.banking.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/** Enables @CreatedDate / @LastModifiedDate population (see AuditableEntity). */
@Configuration
@EnableJpaAuditing
public class JpaConfig {
}

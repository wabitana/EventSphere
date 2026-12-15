package com.eventsphere.eventsphere.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Enables asynchronous execution for non-critical email notifications outside WebMvc slice tests.
 */
@Configuration
@EnableAsync
public class AsyncConfig {
}

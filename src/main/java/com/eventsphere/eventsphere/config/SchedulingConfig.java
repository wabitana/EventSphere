package com.eventsphere.eventsphere.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Enables scheduled background tasks outside WebMvc test slices.
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}

package com.yokaiworks.kon_backend.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Async ve Scheduled işlemleri aktif eder.
 */
@Configuration
@EnableAsync
@EnableScheduling
public class AsyncConfig {}
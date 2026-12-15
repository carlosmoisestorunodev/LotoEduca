package com.lotoeduca.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

@Configuration
public class SchedulerConfig {

    private static final int DEALER_POOL_SIZE = 8;

    @Bean(name = "dealerTaskScheduler")
    public ThreadPoolTaskScheduler dealerTaskScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(DEALER_POOL_SIZE);
        scheduler.setThreadNamePrefix("lotoeduca-dealer-");
        scheduler.setRemoveOnCancelPolicy(true);
        scheduler.setWaitForTasksToCompleteOnShutdown(false);
        scheduler.initialize();
        return scheduler;
    }
}

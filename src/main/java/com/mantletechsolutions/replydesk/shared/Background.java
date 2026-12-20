package com.mantletechsolutions.replydesk.shared;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Work done after the answer has gone back: drafts and notice emails. */
@Configuration
@EnableScheduling
public class Background {
    @Bean(destroyMethod = "shutdown")
    public ExecutorService backgroundExecutor() { return Executors.newVirtualThreadPerTaskExecutor(); }
}

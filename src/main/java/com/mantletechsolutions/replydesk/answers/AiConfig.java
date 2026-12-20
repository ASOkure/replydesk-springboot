package com.mantletechsolutions.replydesk.answers;

import com.mantletechsolutions.replydesk.shared.AppProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AiConfig {
    @Bean
    AiAccount aiAccount(AppProperties props) {
        String key = props.ai() == null ? null : props.ai().key();
        String model = props.ai() == null ? null : props.ai().model();
        return new AiAccount() {
            @Override public String platformKey() { return key == null || key.isBlank() ? null : key; }
            @Override public String model() { return model; }
        };
    }
}

package com.mantletechsolutions.replydesk;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ReplyDeskApplication {
    public static void main(String[] args) {
        SpringApplication.run(ReplyDeskApplication.class, args);
    }
}

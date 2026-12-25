package com.waihang.esp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class EnterpriseServicePlatformApplication {
    public static void main(String[] args) {
        SpringApplication.run(EnterpriseServicePlatformApplication.class, args);
    }
}

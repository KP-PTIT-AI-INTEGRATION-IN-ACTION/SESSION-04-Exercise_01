package com.re;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

import java.util.Arrays;

@SpringBootApplication
public class ReSession04Homework01Application {

    private static final Logger log = LoggerFactory.getLogger(ReSession04Homework01Application.class);

    public static void main(String[] args) {
        SpringApplication.run(ReSession04Homework01Application.class, args);
    }

    @Bean
    public CommandLineRunner runner(Environment env) {
        return args -> {
            String activeProfiles = Arrays.toString(env.getActiveProfiles());
            String appName = env.getProperty("spring.application.name");
            String provider = env.getProperty("app.llm.provider");
            String model = env.getProperty("app.llm.model-name");
            String baseUrl = env.getProperty("app.llm.base-url");

            log.info("====================================================================");
            log.info("🚀 [HYBRID AI SYSTEM INITIALIZED] Ứng dụng: {}", appName);
            log.info("🎯 Active Profile      : {}", activeProfiles);
            log.info("🤖 AI Provider         : {}", provider);
            log.info("🧠 Model LLM           : {}", model);
            log.info("🌐 Base URL Endpoint   : {}", baseUrl);
            log.info("📡 API Config Endpoint : http://localhost:8080/api/v1/incident/config");
            log.info("====================================================================");
        };
    }
}


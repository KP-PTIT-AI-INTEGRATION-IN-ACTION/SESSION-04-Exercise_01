package com.re.controller;

import com.re.dto.SystemConfigResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/**
 * REST Controller cung cấp thông tin cấu hình hệ thống và LLM Model đang hoạt động
 * theo từng Profile (Local / Cloud).
 */
@RestController
@RequestMapping("/api/v1/incident")
public class SystemConfigController {

    private static final Logger log = LoggerFactory.getLogger(SystemConfigController.class);

    private final Environment environment;

    @Value("${spring.application.name}")
    private String applicationName;

    @Value("${app.llm.environment:default}")
    private String llmEnvironment;

    @Value("${app.llm.provider:Default Provider}")
    private String provider;

    @Value("${app.llm.model-name:default-model}")
    private String modelName;

    @Value("${app.llm.base-url:N/A}")
    private String baseUrl;

    @Value("${app.llm.description:Default Configuration}")
    private String description;

    public SystemConfigController(Environment environment) {
        this.environment = environment;
    }

    /**
     * Endpoint đối soát cấu hình profile và LLM model hiện tại
     * GET /api/v1/incident/config
     */
    @GetMapping("/config")
    public ResponseEntity<SystemConfigResponse> getSystemConfig() {
        List<String> activeProfiles = Arrays.asList(environment.getActiveProfiles());
        if (activeProfiles.isEmpty()) {
            activeProfiles = Arrays.asList(environment.getDefaultProfiles());
        }

        log.info("==> [SystemConfigController] Kiểm tra cấu hình hệ thống: Active Profile(s)={}, Model={}",
                activeProfiles, modelName);

        SystemConfigResponse response = SystemConfigResponse.builder()
                .applicationName(applicationName)
                .activeProfiles(activeProfiles)
                .environment(llmEnvironment)
                .provider(provider)
                .modelName(modelName)
                .baseUrl(baseUrl)
                .description(description)
                .status("ACTIVE")
                .timestamp(LocalDateTime.now())
                .build();

        return ResponseEntity.ok(response);
    }
}

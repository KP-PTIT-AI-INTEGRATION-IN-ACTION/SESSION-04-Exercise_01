package com.re.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SystemConfigResponse {
    private String applicationName;
    private List<String> activeProfiles;
    private String environment;
    private String provider;
    private String modelName;
    private String baseUrl;
    private String description;
    private String status;
    private LocalDateTime timestamp;
}

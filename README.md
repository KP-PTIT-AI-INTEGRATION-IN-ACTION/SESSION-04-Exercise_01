# BÀI TẬP 1: TRIỂN KHAI CẤU HÌNH ĐA MÔI TRƯỜNG (PROFILES)
## HỆ THỐNG: AI LOGISTICS INCIDENT REPORTER

---

## 📌 1. Bối cảnh & Yêu cầu kỹ thuật
Hệ thống **AI Logistics Incident Reporter** được thiết kế theo kiến trúc **Hybrid AI**:
* **Môi trường Local (`local`):** Kết nối tới mô hình `qwen2.5-coder:7b` chạy cục bộ thông qua Ollama cổng `11434` nhằm bảo mật dữ liệu logistics nội bộ và tiết kiệm chi phí tính toán.
* **Môi trường Cloud (`cloud`):** Kết nối tới mô hình `google/gemini-2.5-flash` qua cổng Aggregator OpenRouter theo chuẩn OpenAI API, tự động đọc `ROUTER_API_KEY` từ biến môi trường.
* **Mục tiêu:** Chuyển đổi linh hoạt giữa các môi trường chỉ bằng tham số `--spring.profiles.active` mà **không cần sửa đổi bất kỳ dòng mã Java nào**.

---

## ⚙️ 2. Cấu trúc Cấu hình & Biến môi trường

### 2.1. Tệp `.env` & `.env.example`
* [`.env.example`](.env.example):
```env
# Profile: local | cloud
SPRING_PROFILES_ACTIVE=local
SERVER_PORT=8080

# Local (Ollama)
OLLAMA_BASE_URL=http://localhost:11434
OLLAMA_MODEL=qwen2.5-coder:7b

# Cloud (OpenRouter)
ROUTER_API_KEY=your_openrouter_api_key_here
OPENROUTER_BASE_URL=https://openrouter.ai/api/v1
OPENROUTER_MODEL=google/gemini-2.5-flash
```

### 2.2. Ba tệp cấu hình Properties của Spring Boot
1. [`application.properties`](src/main/resources/application.properties): Khai báo tên ứng dụng và profile mặc định.
```properties
spring.application.name=ai-logistics-incident-reporter
spring.profiles.active=${SPRING_PROFILES_ACTIVE:local}
server.port=${SERVER_PORT:8080}
```

2. [`application-local.properties`](src/main/resources/application-local.properties): Cấu hình Ollama cục bộ.
```properties
spring.ai.ollama.base-url=${OLLAMA_BASE_URL:http://localhost:11434}
spring.ai.ollama.chat.options.model=${OLLAMA_MODEL:qwen2.5-coder:7b}
spring.ai.ollama.chat.enabled=true
spring.ai.ollama.embedding.enabled=false

spring.ai.openai.api-key=dummy-local-key
spring.ai.openai.chat.enabled=false
spring.ai.openai.embedding.enabled=false

app.llm.provider=Ollama (Local Infrastructure)
app.llm.model-name=${OLLAMA_MODEL:qwen2.5-coder:7b}
app.llm.base-url=${OLLAMA_BASE_URL:http://localhost:11434}
app.llm.environment=local
app.llm.description=Chạy mô hình cục bộ qua Ollama nhằm bảo mật dữ liệu logistics nội bộ và tiết kiệm chi phí
```

3. [`application-cloud.properties`](src/main/resources/application-cloud.properties): Cấu hình OpenRouter đám mây.
```properties
spring.ai.openai.base-url=${OPENROUTER_BASE_URL:https://openrouter.ai/api/v1}
spring.ai.openai.api-key=${ROUTER_API_KEY}
spring.ai.openai.chat.options.model=${OPENROUTER_MODEL:google/gemini-2.5-flash}
spring.ai.openai.chat.enabled=true
spring.ai.openai.embedding.enabled=false

spring.ai.ollama.chat.enabled=false
spring.ai.ollama.embedding.enabled=false

app.llm.provider=OpenRouter (Cloud Aggregator)
app.llm.model-name=${OPENROUTER_MODEL:google/gemini-2.5-flash}
app.llm.base-url=${OPENROUTER_BASE_URL:https://openrouter.ai/api/v1}
app.llm.environment=cloud
app.llm.description=Chạy mô hình điện toán đám mây qua OpenRouter tương thích chuẩn OpenAI API
```

---

## 💻 3. Mã nguồn Class `SystemConfigController`
Endpoint: `GET /api/v1/incident/config` dùng để đối soát profile và model LLM đang hoạt động.

* File: [`src/main/java/com/re/controller/SystemConfigController.java`](src/main/java/com/re/controller/SystemConfigController.java)
```java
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

    @GetMapping("/config")
    public ResponseEntity<SystemConfigResponse> getSystemConfig() {
        List<String> activeProfiles = Arrays.asList(environment.getActiveProfiles());
        if (activeProfiles.isEmpty()) {
            activeProfiles = Arrays.asList(environment.getDefaultProfiles());
        }

        log.info("==> [SystemConfigController] Kiểm tra cấu hình: Active Profile(s)={}, Model={}",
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
```

---

## 📖 4. Giải thích cơ chế nạp Profile động của Spring Boot

1. **Phân cấp nạp cấu hình (Property Source Ordering):**
   * Spring Boot khởi tạo `ConfigDataEnvironmentPostProcessor` để nạp tệp `application.properties` gốc trước nhằm đọc các cấu hình toàn cục và profile mặc định (`spring.profiles.active=local`).
   * Khi một profile cụ thể được kích hoạt (như `local` hoặc `cloud`), Spring Boot sẽ tìm và nạp bổ sung tệp `application-{profile}.properties`. Các thuộc tính trong tệp đặc tả này có độ ưu tiên cao hơn và sẽ tự động **ghi đè (override)** thuộc tính cùng tên ở tệp gốc.

2. **Cơ chế truyền tham số dòng lệnh (`--spring.profiles.active`):**
   * Theo thứ tự ưu tiên của Spring Boot, **Command-Line Arguments** có độ ưu tiên cao nhất, vượt qua giá trị tĩnh trong file `application.properties`.
   * Khi truyền `--spring.profiles.active=cloud`, Spring Boot lập tức chuyển profile hoạt động sang `cloud`, nạp `application-cloud.properties` và đọc biến môi trường `${ROUTER_API_KEY}`.

3. **Khởi tạo Bean theo điều kiện (Conditional Bean Registration):**
   * Dựa vào cấu hình bật/tắt (như `spring.ai.ollama.chat.enabled` và `spring.ai.openai.chat.enabled`), các module Auto-Configuration của Spring AI sẽ quyết định nạp `OllamaChatModel` hay `OpenAiChatModel` vào Spring Context.
   * Giúp toàn bộ hệ thống chuyển đổi mô hình AI hoàn toàn trong suốt mà không cần thay đổi source code.

---

## 📸 5. MINH CHỨNG CHẠY THỰC TẾ (EXECUTION PROOF)

### 🔹 5.1. Minh chứng chạy Profile LOCAL

#### Lệnh khởi chạy:
```bash
./gradlew bootRun --args='--spring.profiles.active=local'
```

#### Log Console khởi chạy thực tế:
```text
  .   ____          _            __ _ _
 /\\ / ___'_ __ _ _(_)_ __  __ _ \ \ \ \
( ( )\___ | '_ | '_| | '_ \/ _` | \ \ \ \
 \\/  ___)| |_)| | | | | || (_| |  ) ) ) )
  '  |____| .__|_| |_|_| |_\__, | / / / /
 =========|_|==============|___/=/_/_/_/

 :: Spring Boot ::                (v3.4.1)

2026-08-19T15:27:08.541+07:00  INFO 46606 --- [ai-logistics-incident-reporter] [           main] c.re.ReSession04Homework01Application    : Starting ReSession04Homework01Application using Java 17.0.18 with PID 46606
2026-08-19T15:27:08.542+07:00  INFO 46606 --- [ai-logistics-incident-reporter] [           main] c.re.ReSession04Homework01Application    : The following 1 profile is active: "local"
2026-08-19T15:27:08.886+07:00  INFO 46606 --- [ai-logistics-incident-reporter] [           main] o.s.b.w.embedded.tomcat.TomcatWebServer  : Tomcat initialized with port 8080 (http)
2026-08-19T15:27:08.890+07:00  INFO 46606 --- [ai-logistics-incident-reporter] [           main] o.apache.catalina.core.StandardService   : Starting service [Tomcat]
2026-08-19T15:27:08.891+07:00  INFO 46606 --- [ai-logistics-incident-reporter] [           main] o.apache.catalina.core.StandardEngine    : Starting Servlet engine: [Apache Tomcat/10.1.34]
2026-08-19T15:27:08.909+07:00  INFO 46606 --- [ai-logistics-incident-reporter] [           main] w.s.c.ServletWebServerApplicationContext : Root WebApplicationContext: initialization completed in 295 ms
2026-08-19T15:27:09.140+07:00  INFO 46606 --- [ai-logistics-incident-reporter] [           main] o.s.b.w.embedded.tomcat.TomcatWebServer  : Tomcat started on port 8080 (http) with context path '/'
2026-08-19T15:27:09.145+07:00  INFO 46606 --- [ai-logistics-incident-reporter] [           main] c.re.ReSession04Homework01Application    : Started ReSession04Homework01Application in 0.711 seconds (process running for 0.808)
2026-08-19T15:27:09.146+07:00  INFO 46606 --- [ai-logistics-incident-reporter] [           main] c.re.ReSession04Homework01Application    : ====================================================================
2026-08-19T15:27:09.146+07:00  INFO 46606 --- [ai-logistics-incident-reporter] [           main] c.re.ReSession04Homework01Application    : 🚀 [HYBRID AI SYSTEM INITIALIZED] Ứng dụng: ai-logistics-incident-reporter
2026-08-19T15:27:09.146+07:00  INFO 46606 --- [ai-logistics-incident-reporter] [           main] c.re.ReSession04Homework01Application    : 🎯 Active Profile      : [local]
2026-08-19T15:27:09.147+07:00  INFO 46606 --- [ai-logistics-incident-reporter] [           main] c.re.ReSession04Homework01Application    : 🤖 AI Provider         : Ollama (Local Infrastructure)
2026-08-19T15:27:09.147+07:00  INFO 46606 --- [ai-logistics-incident-reporter] [           main] c.re.ReSession04Homework01Application    : 🧠 Model LLM           : qwen2.5-coder:7b
2026-08-19T15:27:09.147+07:00  INFO 46606 --- [ai-logistics-incident-reporter] [           main] c.re.ReSession04Homework01Application    : 🌐 Base URL Endpoint   : http://localhost:11434
2026-08-19T15:27:09.147+07:00  INFO 46606 --- [ai-logistics-incident-reporter] [           main] c.re.ReSession04Homework01Application    : 📡 API Config Endpoint : http://localhost:8080/api/v1/incident/config
2026-08-19T15:27:09.147+07:00  INFO 46606 --- [ai-logistics-incident-reporter] [           main] c.re.ReSession04Homework01Application    : ====================================================================
```

#### Kết quả gọi Endpoint `GET /api/v1/incident/config` (Profile Local):
```bash
curl -s http://localhost:8080/api/v1/incident/config
```
```json
{
  "applicationName": "ai-logistics-incident-reporter",
  "activeProfiles": [
    "local"
  ],
  "environment": "local",
  "provider": "Ollama (Local Infrastructure)",
  "modelName": "qwen2.5-coder:7b",
  "baseUrl": "http://localhost:11434",
  "description": "Chạy mô hình cục bộ qua Ollama nhằm bảo mật dữ liệu logistics nội bộ và tiết kiệm chi phí",
  "status": "ACTIVE",
  "timestamp": "2026-08-19T15:27:24.658645"
}
```

---

### 🔹 5.2. Minh chứng chạy Profile CLOUD

#### Lệnh khởi chạy:
```bash
ROUTER_API_KEY="sk-or-v1-demo-hybrid-ai-key" ./gradlew bootRun --args='--spring.profiles.active=cloud'
```

#### Log Console khởi chạy thực tế:
```text
  .   ____          _            __ _ _
 /\\ / ___'_ __ _ _(_)_ __  __ _ \ \ \ \
( ( )\___ | '_ | '_| | '_ \/ _` | \ \ \ \
 \\/  ___)| |_)| | | | | || (_| |  ) ) ) )
  '  |____| .__|_| |_|_| |_\__, | / / / /
 =========|_|==============|___/=/_/_/_/

 :: Spring Boot ::                (v3.4.1)

2026-08-19T15:27:34.730+07:00  INFO 46643 --- [ai-logistics-incident-reporter] [           main] c.re.ReSession04Homework01Application    : Starting ReSession04Homework01Application using Java 17.0.18 with PID 46643
2026-08-19T15:27:34.731+07:00  INFO 46643 --- [ai-logistics-incident-reporter] [           main] c.re.ReSession04Homework01Application    : The following 1 profile is active: "cloud"
2026-08-19T15:27:35.158+07:00  INFO 46643 --- [ai-logistics-incident-reporter] [           main] o.s.b.w.embedded.tomcat.TomcatWebServer  : Tomcat initialized with port 8080 (http)
2026-08-19T15:27:35.165+07:00  INFO 46643 --- [ai-logistics-incident-reporter] [           main] o.apache.catalina.core.StandardService   : Starting service [Tomcat]
2026-08-19T15:27:35.165+07:00  INFO 46643 --- [ai-logistics-incident-reporter] [           main] o.apache.catalina.core.StandardEngine    : Starting Servlet engine: [Apache Tomcat/10.1.34]
2026-08-19T15:27:35.192+07:00  INFO 46643 --- [ai-logistics-incident-reporter] [           main] w.s.c.ServletWebServerApplicationContext : Root WebApplicationContext: initialization completed in 378 ms
2026-08-19T15:27:35.471+07:00  INFO 46643 --- [ai-logistics-incident-reporter] [           main] o.s.b.w.embedded.tomcat.TomcatWebServer  : Tomcat started on port 8080 (http) with context path '/'
2026-08-19T15:27:35.476+07:00  INFO 46643 --- [ai-logistics-incident-reporter] [           main] c.re.ReSession04Homework01Application    : Started ReSession04Homework01Application in 0.89 seconds (process running for 1.018)
2026-08-19T15:27:35.477+07:00  INFO 46643 --- [ai-logistics-incident-reporter] [           main] c.re.ReSession04Homework01Application    : ====================================================================
2026-08-19T15:27:35.477+07:00  INFO 46643 --- [ai-logistics-incident-reporter] [           main] c.re.ReSession04Homework01Application    : 🚀 [HYBRID AI SYSTEM INITIALIZED] Ứng dụng: ai-logistics-incident-reporter
2026-08-19T15:27:35.478+07:00  INFO 46643 --- [ai-logistics-incident-reporter] [           main] c.re.ReSession04Homework01Application    : 🎯 Active Profile      : [cloud]
2026-08-19T15:27:35.478+07:00  INFO 46643 --- [ai-logistics-incident-reporter] [           main] c.re.ReSession04Homework01Application    : 🤖 AI Provider         : OpenRouter (Cloud Aggregator)
2026-08-19T15:27:35.478+07:00  INFO 46643 --- [ai-logistics-incident-reporter] [           main] c.re.ReSession04Homework01Application    : 🧠 Model LLM           : google/gemini-2.5-flash
2026-08-19T15:27:35.478+07:00  INFO 46643 --- [ai-logistics-incident-reporter] [           main] c.re.ReSession04Homework01Application    : 🌐 Base URL Endpoint   : https://openrouter.ai/api/v1
2026-08-19T15:27:35.478+07:00  INFO 46643 --- [ai-logistics-incident-reporter] [           main] c.re.ReSession04Homework01Application    : 📡 API Config Endpoint : http://localhost:8080/api/v1/incident/config
2026-08-19T15:27:35.478+07:00  INFO 46643 --- [ai-logistics-incident-reporter] [           main] c.re.ReSession04Homework01Application    : ====================================================================
```

#### Kết quả gọi Endpoint `GET /api/v1/incident/config` (Profile Cloud):
```bash
curl -s http://localhost:8080/api/v1/incident/config
```
```json
{
  "applicationName": "ai-logistics-incident-reporter",
  "activeProfiles": [
    "cloud"
  ],
  "environment": "cloud",
  "provider": "OpenRouter (Cloud Aggregator)",
  "modelName": "google/gemini-2.5-flash",
  "baseUrl": "https://openrouter.ai/api/v1",
  "description": "Chạy mô hình điện toán đám mây qua OpenRouter tương thích chuẩn OpenAI API",
  "status": "ACTIVE",
  "timestamp": "2026-08-19T15:27:57.540979"
}
```

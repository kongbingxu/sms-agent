package com.br.sms.agentweb.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.examples.Example;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.MediaType;
import lombok.extern.slf4j.Slf4j;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * SpringDoc OpenAPI (Swagger) 配置
 */
@Slf4j
@Configuration
public class OpenApiConfig {

    private static final String SANDBOX_EXAMPLE_PATH = "openapi/examples/sandbox-debug-request.json";
    private static final String PATH_DEBUG_SANDBOX = "/api/v1/agent-config/debug-sandbox";

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("SMS Agent Web API")
                        .description("AI短信 Web 交互服务接口文档")
                        .version("1.0.0")
                        .contact(new Contact()
                                .name("SMS Agent")));
    }

    /**
     * 为调试沙箱接口注入请求体样例，便于前端在 Swagger 中直接使用。
     * 样例来源：resources/openapi/examples/sandbox-debug-request.json（与 .cursor/tests/strategy31-debug-sandbox-request.json 结构一致）
     */
    @Bean
    public OpenApiCustomizer sandboxDebugRequestExampleCustomizer() {
        return openApi -> {
            if (openApi.getPaths() == null) {
                return;
            }
            var pathItem = openApi.getPaths().get(PATH_DEBUG_SANDBOX);
            if (pathItem == null || pathItem.getPost() == null) {
                return;
            }
            var operation = pathItem.getPost();
            var requestBody = operation.getRequestBody();
            if (requestBody == null || requestBody.getContent() == null) {
                return;
            }
            MediaType mediaType = requestBody.getContent().get("application/json");
            if (mediaType == null) {
                return;
            }
            String exampleJson = loadExampleJson();
            if (exampleJson != null) {
                Example example = new Example();
                example.setValue(exampleJson);
                example.setSummary("strategy31 样例（含 chatHistory、模板列表、业务规则、userInput、mockVariable）");
                Map<String, Example> examples = new HashMap<>(mediaType.getExamples() != null ? mediaType.getExamples() : Map.of());
                examples.put("strategy31 完整样例", example);
                mediaType.setExamples(examples);
            }
        };
    }

    private static String loadExampleJson() {
        try {
            ClassPathResource resource = new ClassPathResource(SANDBOX_EXAMPLE_PATH);
            try (InputStream is = resource.getInputStream()) {
                return new String(is.readAllBytes(), StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            log.warn("加载沙箱请求样例失败，path={}, e={}", SANDBOX_EXAMPLE_PATH, e.getMessage());
            return null;
        }
    }
}

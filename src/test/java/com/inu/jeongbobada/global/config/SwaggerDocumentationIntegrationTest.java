package com.inu.jeongbobada.global.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.MethodParameter;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

// #210: Swagger 문서가 실제 API와 다르지 않은지 모든 API에 대해 검사한다.
@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class SwaggerDocumentationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    private JsonNode apiDocs;

    @BeforeEach
    void loadApiDocs() throws Exception {
        apiDocs = new ObjectMapper().readTree(mockMvc.perform(get("/v3/api-docs"))
            .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    // 고치는 방법: 컨트롤러 메서드에 @Operation(summary = "...")을 단다
    @Test
    void 모든_API에_한_줄_요약이_있다() {
        List<String> missing = new ArrayList<>();
        apiDocs.path("paths").properties().forEach(path -> path.getValue().properties().forEach(operation -> {
            if (path.getKey().startsWith("/api/") && operation.getValue().path("summary").asText().isBlank()) {
                missing.add(operation.getKey().toUpperCase() + " " + path.getKey());
            }
        }));
        assertThat(missing).isEmpty();
    }

    // springdoc은 @NotNull만 필수로 표시하고 @NotBlank·@NotEmpty는 표시하지 않는다.
    // 파일은 FileStorage가 검사해서 검증 애노테이션이 없지만 실제로는 필수다.
    // 고치는 방법: 필드에 @Schema(requiredMode = Schema.RequiredMode.REQUIRED)를 단다
    @Test
    void 요청의_필수_필드는_문서에도_필수로_표시된다() {
        Set<Class<?>> requestTypes = new HashSet<>();
        for (HandlerMethod handler : handlerMapping.getHandlerMethods().values()) {
            for (MethodParameter parameter : handler.getMethodParameters()) {
                if (parameter.hasParameterAnnotation(RequestBody.class) || parameter.hasParameterAnnotation(ModelAttribute.class)) {
                    requestTypes.add(parameter.getParameterType());
                }
            }
        }

        int checked = 0;
        List<String> missing = new ArrayList<>();
        for (Class<?> type : requestTypes) {
            Set<String> documented = new HashSet<>();
            apiDocs.at("/components/schemas/" + type.getSimpleName() + "/required")
                .forEach(name -> documented.add(name.asText()));
            for (Field field : type.getDeclaredFields()) {
                if (isRequired(field)) {
                    checked++;
                    if (!documented.contains(field.getName())) {
                        missing.add(type.getSimpleName() + "." + field.getName());
                    }
                }
            }
        }
        assertThat(checked).as("검사한 필수 필드 수 — 0이면 요청 DTO를 찾지 못한 것").isPositive();
        assertThat(missing).isEmpty();
    }

    @Test
    void 없는_과목의_404와_관리자_API의_403이_에러_형식으로_문서화된다() {
        for (String path : List.of("/api/courses/{courseId}", "/api/courses/{courseId}/reviews")) {
            JsonNode responses = apiDocs.path("paths").path(path).path("get").path("responses");
            assertThat(errorSchemaOf(responses.path("404"))).as(path).isEqualTo(OpenApiConfig.ERROR_SCHEMA_REF);
            assertThat(responses.path("200").findValue("$ref").asText()).as(path).contains("ApiResponse");
        }

        List<String> missing = new ArrayList<>();
        apiDocs.path("paths").properties().forEach(path -> path.getValue().properties().forEach(operation -> {
            if (path.getKey().startsWith("/api/admin/")
                && !OpenApiConfig.ERROR_SCHEMA_REF.equals(errorSchemaOf(operation.getValue().path("responses").path("403")))) {
                missing.add(operation.getKey().toUpperCase() + " " + path.getKey());
            }
        }));
        assertThat(missing).isEmpty();
    }

    private static boolean isRequired(Field field) {
        return field.isAnnotationPresent(NotNull.class)
            || field.isAnnotationPresent(NotBlank.class)
            || field.isAnnotationPresent(NotEmpty.class)
            || field.getType() == MultipartFile.class;
    }

    private static String errorSchemaOf(JsonNode response) {
        return response.path("content").path("application/json").path("schema").path("$ref").asText();
    }
}

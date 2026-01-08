package com.camal.crudgeneratorlatest.crudgen.core.gen;

import com.camal.crudgeneratorlatest.crudgen.config.CrudGenProperties;
import com.camal.crudgeneratorlatest.crudgen.core.util.TextFileWriter;

import java.io.IOException;
import java.nio.file.Path;

public class SupportFilesGenerator {

    private final CrudGenProperties props;
    private final Path outRoot;

    public SupportFilesGenerator(CrudGenProperties props, Path outRoot) {
        this.props = props;
        this.outRoot = outRoot;
    }

    public void generate() throws IOException {
        String base = props.getBasePackage();

        Path mainJava = outRoot;                 // .../generated-src/main/java
        Path mainDir = mainJava.getParent();     // .../generated-src/main
        Path resourcesDir = mainDir.resolve("resources");

        // support
        writeJava(base + ".support", "ResourceNotFoundException", resourceNotFoundException(base));
        writeJava(base + ".support", "ApiResponse", apiResponse(base));
        writeJava(base + ".support", "ApiError", apiError(base));
        writeJava(base + ".support", "FieldError", fieldError(base));
        writeJava(base + ".support", "PageResponse", pageResponse(base));
        writeJava(base + ".support", "GlobalExceptionHandler", globalExceptionHandler(base));

        // validation groups
        writeJava(base + ".validation", "ValidationGroups", validationGroups(base));

        // security
        writeJava(base + ".config", "MethodSecurityConfig", methodSecurityConfig(base));
        writeJava(base + ".config", "SecurityConfig", securityConfig(base));

        // openapi
        writeJava(base + ".config", "OpenApiConfig", openApiConfig(base));

        // resources/templates
        TextFileWriter.write(resourcesDir.resolve("application-test.yml"), applicationTestYml(), props.isOverwrite());
        TextFileWriter.write(resourcesDir.resolve("db/migration/V1__baseline.sql"), flywayBaselineSql(), props.isOverwrite());
        TextFileWriter.write(mainDir.getParent().resolve("docker/docker-compose.yml"), dockerComposeYml(), props.isOverwrite());
        TextFileWriter.write(mainDir.getParent().resolve("README_GENERATED.md"), readmeGenerated(), props.isOverwrite());
        TextFileWriter.write(mainDir.getParent().resolve("POM_SNIPPETS.md"), pomSnippets(), props.isOverwrite());
    }

    private void writeJava(String pkg, String cls, String content) throws IOException {
        String rel = pkg.replace('.', '/') + "/" + cls + ".java";
        TextFileWriter.write(outRoot.resolve(rel), content, props.isOverwrite());
    }

    private String resourceNotFoundException(String base) {
        return """
                package %s.support;

                public class ResourceNotFoundException extends RuntimeException {
                    public ResourceNotFoundException(String message) { super(message); }
                }
                """.formatted(base);
    }

    private String apiResponse(String base) {
        return """
                package %s.support;

                import lombok.*;

                import java.time.Instant;

                @Getter
                @Setter
                @NoArgsConstructor
                @AllArgsConstructor
                @Builder
                public class ApiResponse<T> {
                    private boolean success;
                    private T data;
                    private ApiError error;
                    private Instant timestamp;

                    public static <T> ApiResponse<T> ok(T data) {
                        return ApiResponse.<T>builder()
                                .success(true)
                                .data(data)
                                .timestamp(Instant.now())
                                .build();
                    }

                    public static <T> ApiResponse<T> fail(ApiError error) {
                        return ApiResponse.<T>builder()
                                .success(false)
                                .error(error)
                                .timestamp(Instant.now())
                                .build();
                    }
                }
                """.formatted(base);
    }

    private String apiError(String base) {
        return """
                package %s.support;

                import lombok.*;

                import java.util.List;

                @Getter
                @Setter
                @NoArgsConstructor
                @AllArgsConstructor
                @Builder
                public class ApiError {
                    private String code;
                    private String message;
                    private String traceId;
                    private List<FieldError> fieldErrors;
                }
                """.formatted(base);
    }

    private String fieldError(String base) {
        return """
                package %s.support;

                import lombok.*;

                @Getter
                @Setter
                @NoArgsConstructor
                @AllArgsConstructor
                @Builder
                public class FieldError {
                    private String field;
                    private String message;
                }
                """.formatted(base);
    }

    private String pageResponse(String base) {
        return """
                package %s.support;

                import lombok.*;
                import org.springframework.data.domain.Page;

                import java.util.List;

                @Getter
                @Setter
                @NoArgsConstructor
                @AllArgsConstructor
                @Builder
                public class PageResponse<T> {
                    private List<T> items;
                    private int page;
                    private int size;
                    private long totalItems;
                    private int totalPages;
                    private boolean hasNext;
                    private boolean hasPrevious;

                    public static <T> PageResponse<T> from(Page<T> page) {
                        return PageResponse.<T>builder()
                                .items(page.getContent())
                                .page(page.getNumber())
                                .size(page.getSize())
                                .totalItems(page.getTotalElements())
                                .totalPages(page.getTotalPages())
                                .hasNext(page.hasNext())
                                .hasPrevious(page.hasPrevious())
                                .build();
                    }
                }
                """.formatted(base);
    }

    private String globalExceptionHandler(String base) {
        return """
                package %s.support;

                import lombok.extern.slf4j.Slf4j;
                import org.springframework.dao.DataIntegrityViolationException;
                import org.springframework.http.HttpStatus;
                import org.springframework.http.ResponseEntity;
                import org.springframework.web.bind.MethodArgumentNotValidException;
                import org.springframework.web.bind.annotation.ExceptionHandler;
                import org.springframework.web.bind.annotation.RestControllerAdvice;

                import java.util.List;

                @Slf4j
                @RestControllerAdvice
                public class GlobalExceptionHandler {

                    @ExceptionHandler(ResourceNotFoundException.class)
                    public ResponseEntity<ApiResponse<Void>> notFound(ResourceNotFoundException ex) {
                        ApiError err = ApiError.builder()
                                .code("NOT_FOUND")
                                .message(ex.getMessage())
                                .build();
                        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.fail(err));
                    }

                    @ExceptionHandler(MethodArgumentNotValidException.class)
                    public ResponseEntity<ApiResponse<Void>> validation(MethodArgumentNotValidException ex) {
                        List<FieldError> fieldErrors = ex.getBindingResult().getFieldErrors().stream()
                                .map(fe -> FieldError.builder().field(fe.getField()).message(fe.getDefaultMessage()).build())
                                .toList();

                        ApiError err = ApiError.builder()
                                .code("VALIDATION_ERROR")
                                .message("Validation failed")
                                .fieldErrors(fieldErrors)
                                .build();
                        return ResponseEntity.badRequest().body(ApiResponse.fail(err));
                    }

                    @ExceptionHandler(DataIntegrityViolationException.class)
                    public ResponseEntity<ApiResponse<Void>> conflict(DataIntegrityViolationException ex) {
                        log.warn("Data integrity violation: {}", ex.getMessage());
                        ApiError err = ApiError.builder()
                                .code("CONFLICT")
                                .message("Data integrity violation (duplicate or constraint)")
                                .build();
                        return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiResponse.fail(err));
                    }

                    @ExceptionHandler(IllegalArgumentException.class)
                    public ResponseEntity<ApiResponse<Void>> badRequest(IllegalArgumentException ex) {
                        ApiError err = ApiError.builder()
                                .code("BAD_REQUEST")
                                .message(ex.getMessage())
                                .build();
                        return ResponseEntity.badRequest().body(ApiResponse.fail(err));
                    }

                    @ExceptionHandler(Exception.class)
                    public ResponseEntity<ApiResponse<Void>> internal(Exception ex) {
                        log.error("Unexpected error", ex);
                        ApiError err = ApiError.builder()
                                .code("INTERNAL_ERROR")
                                .message("Unexpected error")
                                .build();
                        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(ApiResponse.fail(err));
                    }
                }
                """.formatted(base);
    }

    private String validationGroups(String base) {
        return """
                package %s.validation;

                public final class ValidationGroups {
                    private ValidationGroups() {}
                    public interface Create {}
                    public interface Update {}
                }
                """.formatted(base);
    }

    private String methodSecurityConfig(String base) {
        return """
                package %s.config;

                import org.springframework.context.annotation.Configuration;
                import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

                @Configuration
                @EnableMethodSecurity
                public class MethodSecurityConfig {
                }
                """.formatted(base);
    }

    private String securityConfig(String base) {
        return """
                package %s.config;

                import org.springframework.context.annotation.Bean;
                import org.springframework.context.annotation.Configuration;
                import org.springframework.security.config.Customizer;
                import org.springframework.security.config.annotation.web.builders.HttpSecurity;
                import org.springframework.security.web.SecurityFilterChain;

                @Configuration
                public class SecurityConfig {

                    @Bean
                    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                        return http
                                .csrf(csrf -> csrf.disable())
                                .authorizeHttpRequests(auth -> auth
                                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                                        .requestMatchers("/actuator/**").permitAll()
                                        .requestMatchers("/api/**").rememberMe(Customizer.withDefaults()).authenticated()
                                        .anyRequest().permitAll()
                                )
                                // DEV üçün basic. Prod üçün JWT/OAuth2 keç.
                                .httpBasic(Customizer.withDefaults())
                                .build();
                    }
                }
                """.formatted(base)
                // bəzi Spring versiyalarında rememberMe() çağırışı fərqli ola bilər.
                // Əgər compilation çıxarsa: `.requestMatchers("/api/**").authenticated()` kimi saxla.
                .replace(".requestMatchers(\"/api/**\").rememberMe(Customizer.withDefaults()).authenticated()", ".requestMatchers(\"/api/**\").authenticated()");
    }

    private String openApiConfig(String base) {
        return """
                package %s.config;

                import io.swagger.v3.oas.models.OpenAPI;
                import io.swagger.v3.oas.models.info.Info;
                import org.springframework.context.annotation.Bean;
                import org.springframework.context.annotation.Configuration;

                @Configuration
                public class OpenApiConfig {

                    @Bean
                    public OpenAPI openAPI() {
                        return new OpenAPI()
                                .info(new Info()
                                        .title("Generated API")
                                        .version("1.0.0"));
                    }
                }
                """.formatted(base);
    }

    private String applicationTestYml() {
        return """
                spring:
                  datasource:
                    url: jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1;MODE=PostgreSQL
                    driver-class-name: org.h2.Driver
                    username: sa
                    password:
                  jpa:
                    hibernate:
                      ddl-auto: create-drop
                    properties:
                      hibernate:
                        format_sql: true
                logging:
                  level:
                    org.hibernate.SQL: warn
                """;
    }

    private String flywayBaselineSql() {
        return """
                -- Baseline migration (placeholder)
                -- Add your tables or let Hibernate generate in dev.
                """;
    }

    private String dockerComposeYml() {
        return """
                services:
                  db:
                    image: postgres:16
                    environment:
                      POSTGRES_USER: app
                      POSTGRES_PASSWORD: app
                      POSTGRES_DB: app
                    ports:
                      - "5432:5432"
                    volumes:
                      - pgdata:/var/lib/postgresql/data
                  pgadmin:
                    image: dpage/pgadmin4:8
                    environment:
                      PGADMIN_DEFAULT_EMAIL: admin@admin.com
                      PGADMIN_DEFAULT_PASSWORD: admin
                    ports:
                      - "5050:80"
                    depends_on:
                      - db
                volumes:
                  pgdata:
                """;
    }

    private String readmeGenerated() {
        return """
                # Generated Assets

                Generated support code includes:
                - ApiResponse / ApiError / PageResponse (Lombok)
                - GlobalExceptionHandler (validation + conflict)
                - MethodSecurityConfig + basic SecurityConfig
                - OpenApiConfig
                - application-test.yml (H2)
                - docker-compose.yml (Postgres)
                - Flyway baseline migration

                Notes:
                - Enable annotation processing for Lombok + MapStruct.
                """;
    }

    private String pomSnippets() {
        return """
                ## Reminder
                - Lombok requires annotation processing enabled.
                - MapStruct + Lombok works best with lombok-mapstruct-binding.
                """;
    }
}

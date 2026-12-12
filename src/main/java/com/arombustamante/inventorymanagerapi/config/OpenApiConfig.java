package com.arombustamante.inventorymanagerapi.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MapSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Swagger UI is available at /swagger-ui.html. Use the "Authorize" button
 * with the token returned by POST /auth/login.
 */
@Configuration
public class OpenApiConfig {

    private static final String BEARER_AUTH = "bearerAuth";
    private static final String PROBLEM_SCHEMA = "ProblemDetail";

    @Bean
    public OpenAPI inventoryOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Inventory Manager API")
                        .description("REST API for managing products and stock, secured with JWT.")
                        .version("1.0.0"))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH))
                .components(new Components()
                        .addSecuritySchemes(BEARER_AUTH, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT"))
                        .addSchemas(PROBLEM_SCHEMA, problemDetailSchema()));
    }

    /**
     * Adds the error responses that GlobalExceptionHandler can return to each endpoint,
     * so they appear in Swagger without repeating annotations on every controller method.
     */
    @Bean
    public OpenApiCustomizer errorResponsesCustomizer() {
        return openApi -> openApi.getPaths().forEach((path, pathItem) ->
                pathItem.readOperationsMap().forEach((method, operation) -> {
                    if (path.startsWith("/auth")) {
                        // Login is public: no token needed
                        operation.setSecurity(List.of());
                        addError(operation, "400", "Invalid request body");
                        addError(operation, "401", "Invalid email or password");
                        return;
                    }

                    boolean hasBody = method == PathItem.HttpMethod.POST || method == PathItem.HttpMethod.PUT;
                    boolean hasId = path.contains("{id}");

                    if (hasBody || hasId) {
                        addError(operation, "400", hasBody ? "Invalid request body or id" : "Invalid id");
                    }
                    addError(operation, "401", "Missing, invalid or expired token");
                    addError(operation, "403", "The user does not have the ADMIN role");
                    if (hasId) {
                        addError(operation, "404", "Product not found");
                    }
                }));
    }

    private static void addError(Operation operation, String code, String description) {
        operation.getResponses().addApiResponse(code, new ApiResponse()
                .description(description)
                .content(new Content().addMediaType("application/problem+json",
                        new MediaType().schema(new Schema<>().$ref("#/components/schemas/" + PROBLEM_SCHEMA)))));
    }

    private static Schema<?> problemDetailSchema() {
        return new ObjectSchema()
                .description("Error response in RFC 9457 (Problem Details) format")
                .addProperty("type", new StringSchema().example("about:blank"))
                .addProperty("title", new StringSchema().example("Not Found"))
                .addProperty("status", new IntegerSchema().example(404))
                .addProperty("detail", new StringSchema().example("Product not found with id: 1"))
                .addProperty("instance", new StringSchema().example("/api/products/1"))
                .addProperty("errors", new MapSchema()
                        .additionalProperties(new StringSchema())
                        .description("Field errors, only present when validation fails"));
    }

}

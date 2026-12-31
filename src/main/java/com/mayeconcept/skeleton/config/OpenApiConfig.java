package com.mayeconcept.skeleton.config;

import io.swagger.v3.oas.models.*;
import io.swagger.v3.oas.models.media.*;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityScheme;
import java.util.List;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpStatus;

@Configuration
public class OpenApiConfig {
    @Bean
    OpenAPI api() {
        var bearer =
                new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT");
        var problem = new ObjectSchema();
        for (var key : List.of("type", "title", "detail", "instance", "code", "requestId"))
            problem.addProperty(key, new StringSchema());
        problem.addProperty("status", new IntegerSchema());
        problem.addProperty("errors", new MapSchema().additionalProperties(new StringSchema()));
        var components =
                new Components()
                        .addSecuritySchemes("bearer", bearer)
                        .addSchemas("Problem", problem);
        return new OpenAPI().components(components);
    }

    @Bean
    OpenApiCustomizer errors() {
        return api -> {
            for (var path : api.getPaths().values()) {
                for (var operation : path.readOperations()) {
                    for (int code : new int[] {400, 401, 403, 404, 409, 429, 500}) {
                        operation
                                .getResponses()
                                .putIfAbsent(Integer.toString(code), errorResponse(code));
                    }
                }
            }
        };
    }

    private ApiResponse errorResponse(int code) {
        var media = new MediaType().schema(new Schema<>().$ref("#/components/schemas/Problem"));
        var content = new Content().addMediaType("application/problem+json", media);
        return new ApiResponse()
                .description(HttpStatus.valueOf(code).getReasonPhrase())
                .content(content);
    }
}

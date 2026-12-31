package com.pt.PerformanceTracker.common.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.GlobalOperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;

import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Swagger: the Authorize button for the Keycloak token, and the allowed roles on every endpoint. */
@Configuration
public class OpenApiConfig
{
    private static final String BEARER = "bearerAuth";
    private static final Pattern ROLE = Pattern.compile("'([A-Z_]+)'");

    @Bean
    public OpenAPI performanceTrackerOpenApi()
    {
        return new OpenAPI()
                .info(new Info().title("Performance Tracker API").version("v1")
                        .description("Click Authorize and paste a Keycloak access token (without \"Bearer\"). Each endpoint lists the roles that may call it."))
                .components(new Components().addSecuritySchemes(BEARER,
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }

    @Bean
    public GlobalOperationCustomizer allowedRolesCustomizer()
    {
        return (operation, handlerMethod) ->
        {
            PreAuthorize rule = AnnotatedElementUtils.findMergedAnnotation(handlerMethod.getMethod(), PreAuthorize.class);

            if (rule == null)
            {
                rule = AnnotatedElementUtils.findMergedAnnotation(handlerMethod.getBeanType(), PreAuthorize.class);
            }

            String roles = rule == null
                    ? "any logged-in user"
                    : ROLE.matcher(rule.value()).results().map(match -> match.group(1)).collect(Collectors.joining(", "));

            String description = operation.getDescription();
            operation.setDescription("Roles: " + roles + (description == null ? "" : "\n\n" + description));

            // Springdoc cannot see the status set in the method body, so it would document 200.
            if (handlerMethod.getMethod().getGenericReturnType().getTypeName().endsWith("ResponseEntity<java.lang.Void>"))
            {
                renameSuccess(operation, "204", "Done, no response body");
            }
            else
            {
                PostMapping post = handlerMethod.getMethodAnnotation(PostMapping.class);

                if (post != null && Stream.of(post.value()).anyMatch(path -> path.equals("/create") || path.equals("/assign")))
                {
                    renameSuccess(operation, "201", "Created");
                }
            }

            return operation;
        };
    }

    private static void renameSuccess(Operation operation, String status, String description)
    {
        ApiResponse success = operation.getResponses().remove("200");

        if (success != null)
        {
            operation.getResponses().addApiResponse(status, success.description(description));
        }
    }
}

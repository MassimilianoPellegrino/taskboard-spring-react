package it.massi.taskboard.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

/**
 * What springdoc cannot read from the controllers: the title of the API and how to authenticate.
 * The documentation exists only with the dev profile: {@code http://localhost:8080/swagger-ui.html}.
 */
@Configuration
public class OpenApiConfig {

    private static final String BEARER = "bearer";

    /**
     * The description of the API.
     * <ul>
     *   <li>The security scheme: a JWT in the {@code Authorization: Bearer ...} header.
     *       Swagger UI shows an "Authorize" button to paste the access token.</li>
     *   <li>The requirement: every operation needs it, except those marked with an empty
     *       {@code @SecurityRequirements} (the open endpoints of {@code AuthController}).</li>
     * </ul>
     *
     * @return the OpenAPI description, completed by springdoc with the endpoints
     */
    @Bean
    OpenAPI taskboardOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("TaskBoard API")
                        .version("1.0")
                        .description("Projects and tasks, each user sees only their own. "
                                + "Log in with POST /api/auth/login, then use the access token with Authorize."))
                .components(new Components().addSecuritySchemes(BEARER, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }
}

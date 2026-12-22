package it.massi.taskboard.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

/** What springdoc cannot read from the controllers: the title of the API and how to authenticate. */
@Configuration
public class OpenApiConfig {

    private static final String BEARER = "bearer";

    /**
     * Every operation requires the access token, except those with an empty {@code @SecurityRequirements}.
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

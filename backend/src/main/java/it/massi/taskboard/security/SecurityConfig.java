package it.massi.taskboard.security;

import java.time.Duration;
import java.util.Base64;
import java.util.List;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import it.massi.taskboard.auth.RefreshCookieProperties;

/** The authorization rules, the validation of the access tokens and CORS. */
@Configuration
@EnableMethodSecurity
@EnableConfigurationProperties({JwtProperties.class, CorsProperties.class, RefreshCookieProperties.class})
public class SecurityConfig {

    public static final String ISSUER = "taskboard";

    /**
     * The only requests that need a CSRF token: the two authenticated by the refresh token cookie. The
     * others use the {@code Authorization} header, which the browser never adds by itself.
     */
    private static final RequestMatcher COOKIE_AUTHENTICATED = new OrRequestMatcher(
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/auth/refresh"),
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/auth/logout"));

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // in the chain, because the preflight has no token: it must be answered before authentication
                .cors(Customizer.withDefaults())
                // spa(): the token goes in a cookie readable by JavaScript and comes back in a header.
                // A second defense, after SameSite=Strict on the refresh token cookie.
                .csrf(csrf -> csrf
                        .spa()
                        .requireCsrfProtectionMatcher(COOKIE_AUTHENTICATED))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // without it every error (400, 404...) would turn into a 401
                        .requestMatchers("/error").permitAll()
                        // the API documentation: only exists with the dev profile (application-dev.yml)
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers(HttpMethod.POST,
                                "/api/auth/register", "/api/auth/login",
                                "/api/auth/refresh", "/api/auth/logout").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/auth/csrf").permitAll()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth.jwt(Customizer.withDefaults()));
        return http.build();
    }

    /** Fails at startup, with a clear message, if the secret is missing or too short. */
    @Bean
    SecretKey jwtSecretKey(JwtProperties properties) {
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(properties.secret());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new IllegalStateException(
                    "taskboard.jwt.secret is missing or not Base64: set JWT_SECRET (see .env.example)", e);
        }
        if (bytes.length < 32) {
            throw new IllegalStateException(
                    "taskboard.jwt.secret must be at least 32 bytes (256 bits) for HS256, it is " + bytes.length);
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    /** Accepts only HS256: a token with another {@code alg}, {@code none} included, is rejected. */
    @Bean
    JwtDecoder jwtDecoder(SecretKey jwtSecretKey) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtSecretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
        return decoder;
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(CorsProperties properties) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(properties.allowedOrigins());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-XSRF-TOKEN"));
        // for the refresh token cookie; with the Vite proxy and nginx the origin is the same, and CORS does not apply
        config.setAllowCredentials(true);
        config.setExposedHeaders(List.of("Location"));
        config.setMaxAge(Duration.ofHours(1));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }
}

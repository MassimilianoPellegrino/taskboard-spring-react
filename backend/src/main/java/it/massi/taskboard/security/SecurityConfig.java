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

/**
 * Who can call what, and how a request proves who it comes from.
 * <p>
 * Everything a request needs to get past the filter chain is here: the rules, the check of the
 * access token (JWT) and CORS. The beans that only the login needs (password encoder,
 * authentication manager, token encoder) are in {@link AuthenticationConfig}: so the controller
 * tests can import this class alone with {@code @Import(SecurityConfig.class)}.
 */
@Configuration
@EnableMethodSecurity
@EnableConfigurationProperties({JwtProperties.class, CorsProperties.class, RefreshCookieProperties.class})
public class SecurityConfig {

    /** Written in every access token ({@code iss}) and required when one comes back. */
    public static final String ISSUER = "taskboard";

    /**
     * The only requests that need a CSRF token: the two that the refresh token cookie authenticates.
     * Every other request is authenticated by the {@code Authorization} header, which the browser
     * never adds by itself: a malicious site cannot forge it, so there is no CSRF to defend against.
     */
    private static final RequestMatcher COOKIE_AUTHENTICATED = new OrRequestMatcher(
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/auth/refresh"),
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/auth/logout"));

    /**
     * The rules of the filter chain.
     *
     * @param http the builder of the chain
     * @return the chain
     * @throws Exception if the configuration is not valid
     */
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // CORS inside the chain: the browser's preflight (OPTIONS) has no token,
                // it must be answered before the authentication is required.
                .cors(Customizer.withDefaults())
                // CSRF only where a cookie authenticates the request: refresh and logout.
                // spa(): the token goes in the XSRF-TOKEN cookie, readable by JavaScript,
                // and comes back in the X-XSRF-TOKEN header. A malicious site can make the browser
                // send our cookies, but it cannot read them, so it cannot write the header.
                // It adds to SameSite=Strict on the refresh token cookie: two defenses, not one.
                .csrf(csrf -> csrf
                        .spa()
                        .requireCsrfProtectionMatcher(COOKIE_AUTHENTICATED))
                // No session, no JSESSIONID: every request brings its own token.
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // Read from top to bottom, the first rule that matches wins: from the most specific.
                .authorizeHttpRequests(auth -> auth
                        // without it every error (400, 404...) would turn into a 401
                        .requestMatchers("/error").permitAll()
                        // the API documentation: only exists with the dev profile (application-dev.yml)
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        // you cannot have a token before logging in
                        .requestMatchers(HttpMethod.POST,
                                "/api/auth/register", "/api/auth/login",
                                "/api/auth/refresh", "/api/auth/logout").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/auth/csrf").permitAll()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                // the BearerTokenAuthenticationFilter: reads "Authorization: Bearer ...",
                // checks it with the JwtDecoder below
                .oauth2ResourceServer(oauth -> oauth.jwt(Customizer.withDefaults()));
        return http.build();
    }

    /**
     * The key that signs and checks the access tokens, read from {@code taskboard.jwt.secret}.
     * <p>
     * It fails at startup, with a clear message, if the secret is missing or too short:
     * better than an obscure error at the first login.
     *
     * @param properties the JWT settings
     * @return the HMAC-SHA256 key
     */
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

    /**
     * Checks the access tokens: signature, expiration (with 60 seconds of tolerance) and issuer.
     * Only HS256 is accepted: a token with another {@code alg}, {@code none} included, is rejected.
     *
     * @param jwtSecretKey the key
     * @return the decoder used by the filter chain
     */
    @Bean
    JwtDecoder jwtDecoder(SecretKey jwtSecretKey) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtSecretKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
        return decoder;
    }

    /**
     * Which other origins may call the API from a browser.
     *
     * @param properties the CORS settings
     * @return the configuration, applied to {@code /api/**}
     */
    @Bean
    CorsConfigurationSource corsConfigurationSource(CorsProperties properties) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(properties.allowedOrigins());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-XSRF-TOKEN"));
        // the refresh token is a cookie: a frontend on another origin needs this to send it.
        // With the Vite proxy and nginx the frontend is on the same origin, and CORS does not apply.
        config.setAllowCredentials(true);
        // the 201 responses have the address of the new resource here: React must be able to read it
        config.setExposedHeaders(List.of("Location"));
        // the browser remembers the answer to the preflight for an hour
        config.setMaxAge(Duration.ofHours(1));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }
}

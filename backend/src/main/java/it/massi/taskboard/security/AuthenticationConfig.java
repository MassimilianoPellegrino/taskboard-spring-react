package it.massi.taskboard.security;

import javax.crypto.SecretKey;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * The beans needed to log in: checking a password and issuing a token.
 * Every other request only needs {@link SecurityConfig}.
 */
@Configuration
public class AuthenticationConfig {

    /**
     * Hashes the passwords at registration and compares them at login.
     *
     * @return BCrypt with the default cost (10)
     */
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * Checks username and password: loads the user with the {@link UserDetailsService}
     * and compares the password with the {@link PasswordEncoder}.
     * The login endpoint calls it directly, so it must be a bean.
     *
     * @param userDetailsService reads the users from the database
     * @param passwordEncoder    BCrypt
     * @return the authentication manager
     */
    @Bean
    AuthenticationManager authenticationManager(UserDetailsService userDetailsService,
                                                PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(provider);
    }

    /**
     * Signs the access tokens, with the same key the {@code JwtDecoder} uses to check them.
     *
     * @param jwtSecretKey the key defined in {@link SecurityConfig}
     * @return the encoder
     */
    @Bean
    JwtEncoder jwtEncoder(SecretKey jwtSecretKey) {
        return NimbusJwtEncoder.withSecretKey(jwtSecretKey).build();
    }
}

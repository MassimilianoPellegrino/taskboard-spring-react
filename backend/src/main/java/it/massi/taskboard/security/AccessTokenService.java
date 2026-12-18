package it.massi.taskboard.security;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import it.massi.taskboard.user.AppUser;

/**
 * Creates the access tokens: short-lived JWTs, signed with HS256.
 * <p>
 * Anyone can read the payload (it is Base64, not encrypted): only what is needed goes in,
 * nothing sensitive.
 */
@Service
public class AccessTokenService {
    private final JwtEncoder jwtEncoder;
    private final Duration expiration;

    /**
     * Receives the encoder and the settings from Spring.
     *
     * @param jwtEncoder the encoder with the secret key
     * @param properties the JWT settings
     */
    public AccessTokenService(JwtEncoder jwtEncoder, JwtProperties properties) {
        this.jwtEncoder = jwtEncoder;
        this.expiration = properties.accessTokenExpiration();
    }

    /**
     * Creates an access token for a user.
     * <ul>
     *   <li>{@code sub}: the id of the user, not the username. The id never changes,
     *       and the queries can filter by it without reading the users table.</li>
     *   <li>{@code username}: only to show it, for example in the frontend.</li>
     *   <li>{@code roles}: read at every request, without going to the database.
     *       A change of role applies from the next token.</li>
     * </ul>
     *
     * @param user the user who logged in
     * @return the token, as the three Base64 parts separated by dots
     */
    public String createToken(AppUser user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(SecurityConfig.ISSUER)
                .subject(user.getId().toString())
                .claim("username", user.getUsername())
                .claim("roles", List.of(user.getRole().name()))
                .issuedAt(now)
                .expiresAt(now.plus(expiration))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    /**
     * Returns how long an access token is valid.
     *
     * @return the duration from the configuration
     */
    public Duration expiration() {
        return expiration;
    }
}

package it.massi.taskboard.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import it.massi.taskboard.security.JwtProperties;
import it.massi.taskboard.user.AppUser;

/**
 * Issues, rotates and revokes the refresh tokens.
 * <p>
 * It has no {@code @Transactional}: it always runs inside the transaction of {@link AuthService},
 * which decides when to commit. The {@code @Modifying} queries fail if called without one.
 */
@Service
public class RefreshTokenService {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final RefreshTokenRepository repository;
    private final Duration expiration;

    /**
     * Receives the repository and the settings from Spring.
     *
     * @param repository where the refresh tokens are stored
     * @param properties the JWT settings, for the expiration
     */
    public RefreshTokenService(RefreshTokenRepository repository, JwtProperties properties) {
        this.repository = repository;
        this.expiration = properties.refreshTokenExpiration();
    }

    /**
     * Issues the first refresh token of a login: a new family.
     *
     * @param user the user who logged in
     * @return the token to give to the client; only its hash is saved
     */
    public String issueNewFamily(AppUser user) {
        return issue(user, UUID.randomUUID());
    }

    /**
     * Exchanges a refresh token for a new one of the same family (rotation).
     * <ul>
     *   <li>Unknown, expired or revoked → refused.</li>
     *   <li>Already used → someone has a copy: it is the thief or the real user, there is no way to know.
     *       The whole family is revoked, so both have to log in again, and the thief is out.</li>
     * </ul>
     * When it throws after revoking, the revocation must be committed anyway:
     * that is why {@code AuthService.refresh} declares {@code noRollbackFor}.
     *
     * @param token the refresh token sent by the client
     * @return the user and the new refresh token
     * @throws InvalidRefreshTokenException if the token cannot be used
     */
    public Rotation rotate(String token) {
        Instant now = Instant.now();
        RefreshToken current = repository.findByTokenHash(hash(token))
                .orElseThrow(InvalidRefreshTokenException::new);
        if (!current.isActive(now)) {
            throw new InvalidRefreshTokenException();
        }
        if (repository.markUsed(current.getId(), now) == 0) {
            log.warn("Refresh token reused: revoking family {} of user {}",
                    current.getFamilyId(), current.getUser().getId());
            repository.revokeFamily(current.getFamilyId(), now);
            throw new InvalidRefreshTokenException();
        }
        AppUser user = current.getUser();
        return new Rotation(user, issue(user, current.getFamilyId()));
    }

    /**
     * Revokes the family of a refresh token (logout). An unknown token is ignored:
     * the result the client wanted, "this token does not work anymore", is true anyway.
     *
     * @param token the refresh token sent by the client
     */
    public void revoke(String token) {
        repository.findByTokenHash(hash(token))
                .ifPresent(found -> repository.revokeFamily(found.getFamilyId(), Instant.now()));
    }

    private String issue(AppUser user, UUID familyId) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        // URL-safe Base64: the token can travel in JSON, headers and URLs without escaping
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        repository.save(new RefreshToken(user, hash(token), familyId, Instant.now().plus(expiration)));
        return token;
    }

    /**
     * Returns the SHA-256 of a token, in hex (64 characters).
     *
     * @param token the token
     * @return the hash saved in the database
     */
    static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            // every Java runtime must have SHA-256
            throw new IllegalStateException(e);
        }
    }

    /**
     * The result of a rotation.
     *
     * @param user         the owner of the token
     * @param refreshToken the new refresh token
     */
    public record Rotation(AppUser user, String refreshToken) {
    }
}

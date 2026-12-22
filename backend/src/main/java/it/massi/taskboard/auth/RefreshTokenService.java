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
 * It has no {@code @Transactional} on purpose: it always runs inside the transaction of
 * {@link AuthService}, which decides when to commit.
 */
@Service
public class RefreshTokenService {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final RefreshTokenRepository repository;
    private final Duration expiration;

    public RefreshTokenService(RefreshTokenRepository repository, JwtProperties properties) {
        this.repository = repository;
        this.expiration = properties.refreshTokenExpiration();
    }

    public String issueNewFamily(AppUser user) {
        return issue(user, UUID.randomUUID());
    }

    /**
     * Exchanges a refresh token for a new one of the same family.
     * <p>
     * If the token was already used, someone has a copy, and there is no way to know whether it is the
     * thief or the real user: the whole family is revoked, and both have to log in again. The revocation
     * must survive the exception: that is why {@code AuthService.refresh} declares {@code noRollbackFor}.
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

    /** An unknown token is ignored: it does not work anyway, which is what the client wants. */
    public void revoke(String token) {
        repository.findByTokenHash(hash(token))
                .ifPresent(found -> repository.revokeFamily(found.getFamilyId(), Instant.now()));
    }

    private String issue(AppUser user, UUID familyId) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        repository.save(new RefreshToken(user, hash(token), familyId, Instant.now().plus(expiration)));
        return token;
    }

    static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            // every Java runtime must have SHA-256
            throw new IllegalStateException(e);
        }
    }

    public record Rotation(AppUser user, String refreshToken) {
    }
}

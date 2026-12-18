package it.massi.taskboard.auth;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import it.massi.taskboard.user.AppUser;

/**
 * A refresh token, stored in the {@code refresh_tokens} table.
 * <p>
 * Only its SHA-256 hash is saved: like a password, whoever reads the table must not be able to use it.
 * SHA-256 and not BCrypt: the token is 32 random bytes, nobody can guess it by trying,
 * so a fast hash is enough. And a hash without salt gives always the same result,
 * so the token can be found by its hash.
 */
@Entity
@Table(name = "refresh_tokens")
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private AppUser user;

    @Column(nullable = false, length = 64, unique = true)
    private String tokenHash;

    @Column(nullable = false)
    private UUID familyId;

    @Column(nullable = false)
    private Instant expiresAt;

    private Instant usedAt;

    private Instant revokedAt;

    /**
     * Used only by Hibernate.
     */
    protected RefreshToken() {
    }

    /**
     * Creates a new, unused refresh token.
     *
     * @param user      the owner
     * @param tokenHash the SHA-256 of the token, in hex
     * @param familyId  the family: a new one at login, the same one at every refresh
     * @param expiresAt when it stops working
     */
    public RefreshToken(AppUser user, String tokenHash, UUID familyId, Instant expiresAt) {
        this.user = user;
        this.tokenHash = tokenHash;
        this.familyId = familyId;
        this.expiresAt = expiresAt;
    }

    public Long getId() {
        return id;
    }

    public AppUser getUser() {
        return user;
    }

    public UUID getFamilyId() {
        return familyId;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getUsedAt() {
        return usedAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    /**
     * Tells whether the token can still be exchanged, apart from having been used.
     *
     * @param now the current instant
     * @return {@code false} if it is revoked or expired
     */
    public boolean isActive(Instant now) {
        return revokedAt == null && expiresAt.isAfter(now);
    }
}

package it.massi.taskboard.auth;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/**
 * Stores and retrieves the {@link RefreshToken} entities.
 */
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    /**
     * Finds a token by its hash, with its user in the same query.
     *
     * @param tokenHash the SHA-256 of the token, in hex
     * @return the token, or an empty {@code Optional}
     */
    @EntityGraph(attributePaths = "user")
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    /**
     * Marks a token as used, but only if nobody has used it yet.
     * <p>
     * Read and write in one SQL statement: if two requests arrive at the same moment with the
     * same token, the database lets only one of them change the row. The other gets 0.
     * With "read the entity, check usedAt, set it" both could read null and both pass.
     *
     * @param id  the id of the token
     * @param now the current instant
     * @return 1 if this call marked it, 0 if it was already used
     */
    @Modifying
    @Query("update RefreshToken t set t.usedAt = :now where t.id = :id and t.usedAt is null")
    int markUsed(Long id, Instant now);

    /**
     * Revokes all the tokens of a family that are not revoked yet.
     *
     * @param familyId the family
     * @param now      the current instant
     * @return how many tokens were revoked
     */
    @Modifying
    @Query("update RefreshToken t set t.revokedAt = :now where t.familyId = :familyId and t.revokedAt is null")
    int revokeFamily(UUID familyId, Instant now);
}

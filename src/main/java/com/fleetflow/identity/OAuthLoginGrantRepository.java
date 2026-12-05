package com.fleetflow.identity;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OAuthLoginGrantRepository
        extends JpaRepository<OAuthLoginGrant, UUID> {

    Optional<OAuthLoginGrant> findByCodeHash(String codeHash);

    @Modifying
    @Query("""
        UPDATE OAuthLoginGrant g
        SET g.consumedAt = :now
        WHERE g.codeHash = :codeHash
          AND g.consumedAt IS NULL
          AND g.expiresAt > :now
        """)
    int consumeIfValid(
            @Param("codeHash") String codeHash,
            @Param("now") Instant now
    );
}
package com.fleetflow.identity;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OAuthLinkIntentRepository extends JpaRepository<OAuthLinkIntent, UUID> {

    @EntityGraph(attributePaths = "user")
    Optional<OAuthLinkIntent> findByTokenHash(String tokenHash);

    @Modifying
    @Query("delete from OAuthLinkIntent i where i.user.id = :userId and i.provider = :provider and i.consumedAt is null")
    void deletePendingForUser(@Param("userId") UUID userId, @Param("provider") OAuthProvider provider);

    @Modifying
    @Query("update OAuthLinkIntent i set i.consumedAt = :now where i.tokenHash = :tokenHash and i.consumedAt is null and i.expiresAt > :now")
    int consumeIfValid(@Param("tokenHash") String tokenHash, @Param("now") Instant now);
}

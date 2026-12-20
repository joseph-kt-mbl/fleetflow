package com.fleetflow.identity;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OAuthAccountRepository extends JpaRepository<OAuthAccount, UUID> {

    @EntityGraph(attributePaths = "user")
    Optional<OAuthAccount> findByProviderAndProviderSubject(
            OAuthProvider provider,
            String providerSubject
    );

    boolean existsByUser_IdAndProvider(UUID userId, OAuthProvider provider);

    Optional<OAuthAccount> findByUser_IdAndProvider(UUID userId, OAuthProvider provider);

    List<OAuthAccount> findByUser_IdOrderByCreatedAtAsc(UUID userId);

    @EntityGraph(attributePaths = "user")
    Optional<OAuthAccount> findByProviderEmail(String providerEmail);
}

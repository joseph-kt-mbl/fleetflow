package com.fleetflow.common;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TenantSequenceRepository extends JpaRepository<TenantSequence, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from TenantSequence s where s.id = :id")
    Optional<TenantSequence> lockById(@Param("id") String id);
}

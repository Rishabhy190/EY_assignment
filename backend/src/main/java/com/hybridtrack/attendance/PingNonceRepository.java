package com.hybridtrack.attendance;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface PingNonceRepository extends JpaRepository<PingNonce, String> {

    /**
     * Atomically consumes a nonce: returns 1 only for the first use of an unexpired nonce issued to
     * this user. A replayed request finds nothing to delete and gets 0, even under concurrency.
     */
    @Transactional
    @Modifying
    @Query("delete from PingNonce n where n.nonce = :nonce and n.userId = :userId and n.expiresAt > :now")
    int consume(@Param("nonce") String nonce, @Param("userId") UUID userId, @Param("now") Instant now);

    @Transactional
    @Modifying
    @Query("delete from PingNonce n where n.expiresAt <= :now")
    int deleteExpired(@Param("now") Instant now);
}

package com.hybridtrack.device;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DeviceRepository extends JpaRepository<Device, UUID> {

    Optional<Device> findByUserIdAndPublicKey(UUID userId, String publicKey);

    List<Device> findByUserIdOrderByCreatedAtDesc(UUID userId);

    List<Device> findByUserIdInAndStatusOrderByCreatedAt(Collection<UUID> userIds, DeviceStatus status);

    boolean existsByUserIdAndStatus(UUID userId, DeviceStatus status);

    boolean existsByInstallationIdAndUserIdNotAndStatusIn(String installationId, UUID userId,
                                                          Collection<DeviceStatus> statuses);

    /** Revokes the user's current active device(s) so a newly approved one can become the single ACTIVE device. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Device d set d.status = com.hybridtrack.device.DeviceStatus.REVOKED "
            + "where d.userId = :userId and d.status = com.hybridtrack.device.DeviceStatus.ACTIVE")
    int revokeActiveDevices(@Param("userId") UUID userId);
}

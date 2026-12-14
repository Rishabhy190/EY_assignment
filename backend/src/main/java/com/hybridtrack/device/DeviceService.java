package com.hybridtrack.device;

import com.hybridtrack.common.audit.AuditService;
import com.hybridtrack.common.error.ApiException;
import com.hybridtrack.common.security.CurrentUser;
import com.hybridtrack.device.domain.SignatureVerifier;
import com.hybridtrack.org.AccessPolicy;
import com.hybridtrack.org.OrgService;
import com.hybridtrack.org.User;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Device binding: the defence against buddy punching (a colleague checking in "as you" on their phone)
 * and against scripted requests (no private key, no valid signature).
 *
 * <p>Registration policy (trust on first use): a user's first device becomes ACTIVE immediately;
 * any further device, or a browser installation already bound to someone else, needs the line
 * manager's approval. Approving a device revokes the previous one, so a user has one ACTIVE device.
 */
@Service
public class DeviceService {

    public record DeviceView(UUID id, UUID userId, String userName, String label, DeviceStatus status,
                             boolean sharedInstallation, Instant createdAt) {
    }

    private final DeviceRepository devices;
    private final OrgService orgService;
    private final AccessPolicy accessPolicy;
    private final AuditService audit;
    private final Clock clock;

    public DeviceService(DeviceRepository devices, OrgService orgService, AccessPolicy accessPolicy,
                         AuditService audit, Clock clock) {
        this.devices = devices;
        this.orgService = orgService;
        this.accessPolicy = accessPolicy;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional
    public DeviceView register(CurrentUser user, String publicKey, String installationId, String label) {
        try {
            SignatureVerifier.parsePublicKey(publicKey);
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("INVALID_PUBLIC_KEY", "Public key must be an EC P-256 key in base64 SPKI form");
        }
        var existing = devices.findByUserIdAndPublicKey(user.id(), publicKey);
        if (existing.isPresent()) {
            return toView(existing.get(), user.name());
        }
        boolean shared = devices.existsByInstallationIdAndUserIdNotAndStatusIn(installationId, user.id(),
                Set.of(DeviceStatus.ACTIVE, DeviceStatus.PENDING_APPROVAL));
        boolean hasActive = devices.existsByUserIdAndStatus(user.id(), DeviceStatus.ACTIVE);
        DeviceStatus status = (!hasActive && !shared) ? DeviceStatus.ACTIVE : DeviceStatus.PENDING_APPROVAL;

        Device device = devices.save(new Device(user.id(), publicKey, installationId, label, status, shared, clock.instant()));
        audit.record(user.id(), "DEVICE_REGISTERED", "DEVICE", device.getId(),
                "status=" + status + (shared ? ", installation shared with another user" : ""));
        return toView(device, user.name());
    }

    @Transactional(readOnly = true)
    public List<DeviceView> myDevices(CurrentUser user) {
        return devices.findByUserIdOrderByCreatedAtDesc(user.id()).stream()
                .map(d -> toView(d, user.name()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<DeviceView> pendingForTeam(CurrentUser viewer, UUID teamId) {
        accessPolicy.assertCanManageTeam(viewer, teamId);
        Map<UUID, User> members = orgService.teamMembers(teamId).stream()
                .collect(Collectors.toMap(User::getId, u -> u));
        return devices.findByUserIdInAndStatusOrderByCreatedAt(members.keySet(), DeviceStatus.PENDING_APPROVAL).stream()
                .map(d -> toView(d, members.get(d.getUserId()).getFullName()))
                .toList();
    }

    @Transactional
    public DeviceView approve(CurrentUser viewer, UUID deviceId, String note) {
        Device device = pendingDevice(deviceId);
        User owner = accessPolicy.assertCanManageUser(viewer, device.getUserId());
        devices.revokeActiveDevices(device.getUserId());
        Device reloaded = devices.findById(deviceId).orElseThrow();
        reloaded.approve(viewer.id(), clock.instant());
        audit.record(viewer.id(), "DEVICE_APPROVED", "DEVICE", deviceId, note);
        return toView(reloaded, owner.getFullName());
    }

    @Transactional
    public DeviceView reject(CurrentUser viewer, UUID deviceId, String note) {
        Device device = pendingDevice(deviceId);
        User owner = accessPolicy.assertCanManageUser(viewer, device.getUserId());
        device.reject(viewer.id(), clock.instant());
        audit.record(viewer.id(), "DEVICE_REJECTED", "DEVICE", deviceId, note);
        return toView(device, owner.getFullName());
    }

    /** Returns the device if it belongs to the user and is ACTIVE; otherwise refuses the request. */
    @Transactional(readOnly = true)
    public Device requireActiveDevice(UUID userId, UUID deviceId) {
        return devices.findById(deviceId)
                .filter(d -> d.getUserId().equals(userId) && d.isActive())
                .orElseThrow(() -> ApiException.forbidden("DEVICE_NOT_APPROVED",
                        "This device is not approved for attendance. Ask your manager to approve it."));
    }

    /** Records the ping outcome on the device; returns the consecutive identical-coordinates count. */
    @Transactional
    public int recordPing(UUID deviceId, Instant at, UUID officeId, int distanceM, String locationHash) {
        Device device = devices.findById(deviceId).orElseThrow(() -> ApiException.notFound("Device"));
        return device.recordPing(at, officeId, distanceM, locationHash);
    }

    private Device pendingDevice(UUID deviceId) {
        Device device = devices.findById(deviceId).orElseThrow(() -> ApiException.notFound("Device"));
        if (device.getStatus() != DeviceStatus.PENDING_APPROVAL) {
            throw ApiException.conflict("DEVICE_NOT_PENDING", "Device is not awaiting approval");
        }
        return device;
    }

    private static DeviceView toView(Device d, String userName) {
        return new DeviceView(d.getId(), d.getUserId(), userName, d.getLabel(), d.getStatus(),
                d.isSharedInstallation(), d.getCreatedAt());
    }
}

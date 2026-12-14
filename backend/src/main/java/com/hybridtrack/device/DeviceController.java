package com.hybridtrack.device;

import com.hybridtrack.common.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Devices")
public class DeviceController {

    public record RegisterDeviceRequest(@NotBlank @Size(max = 500) String publicKey,
                                        @NotBlank @Size(max = 64) String installationId,
                                        @NotBlank @Size(max = 100) String label) {
    }

    public record DecisionRequest(@Size(max = 500) String note) {
    }

    private final DeviceService deviceService;

    public DeviceController(DeviceService deviceService) {
        this.deviceService = deviceService;
    }

    @PostMapping("/devices")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register this browser's public key (first device is activated automatically)")
    public DeviceService.DeviceView register(CurrentUser user, @Valid @RequestBody RegisterDeviceRequest request) {
        return deviceService.register(user, request.publicKey(), request.installationId(), request.label());
    }

    @GetMapping("/devices/me")
    @Operation(summary = "My registered devices")
    public List<DeviceService.DeviceView> myDevices(CurrentUser user) {
        return deviceService.myDevices(user);
    }

    @GetMapping("/teams/{teamId}/devices/pending")
    @PreAuthorize("hasRole('MANAGER')")
    @Operation(summary = "Devices awaiting approval in a team I manage")
    public List<DeviceService.DeviceView> pending(CurrentUser user, @PathVariable UUID teamId) {
        return deviceService.pendingForTeam(user, teamId);
    }

    @PostMapping("/devices/{deviceId}/approve")
    @PreAuthorize("hasRole('MANAGER')")
    @Operation(summary = "Approve a pending device (revokes the member's previous device)")
    public DeviceService.DeviceView approve(CurrentUser user, @PathVariable UUID deviceId,
                                            @Valid @RequestBody(required = false) DecisionRequest request) {
        return deviceService.approve(user, deviceId, request == null ? null : request.note());
    }

    @PostMapping("/devices/{deviceId}/reject")
    @PreAuthorize("hasRole('MANAGER')")
    @Operation(summary = "Reject a pending device")
    public DeviceService.DeviceView reject(CurrentUser user, @PathVariable UUID deviceId,
                                           @Valid @RequestBody(required = false) DecisionRequest request) {
        return deviceService.reject(user, deviceId, request == null ? null : request.note());
    }
}

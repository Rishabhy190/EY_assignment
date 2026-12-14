package com.hybridtrack.integrity;

import com.hybridtrack.common.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@PreAuthorize("hasRole('MANAGER')")
@Tag(name = "Integrity review")
public class IntegrityController {

    public enum Decision { APPROVE, REJECT }

    public record ResolveRequest(@NotNull Decision decision, @NotBlank @Size(max = 500) String note) {
    }

    private final IntegrityService integrityService;

    public IntegrityController(IntegrityService integrityService) {
        this.integrityService = integrityService;
    }

    @GetMapping("/teams/{teamId}/integrity-alerts")
    @Operation(summary = "Integrity review queue for a team I manage (omit status for recent history)")
    public List<IntegrityService.AlertView> list(CurrentUser user, @PathVariable UUID teamId,
                                                 @RequestParam(required = false) AlertStatus status) {
        return integrityService.listForTeam(user, teamId, status);
    }

    @PostMapping("/integrity-alerts/{alertId}/resolve")
    @Operation(summary = "Approve (credit the office day) or reject (discard) a flagged check-in")
    public IntegrityService.AlertView resolve(CurrentUser user, @PathVariable UUID alertId,
                                              @Valid @RequestBody ResolveRequest request) {
        return integrityService.resolve(user, alertId, request.decision() == Decision.APPROVE, request.note());
    }
}

package com.hybridtrack.outlier;

import com.hybridtrack.common.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/teams/{teamId}/outliers")
@Tag(name = "Outliers")
public class OutlierController {

    private final OutlierService outlierService;

    public OutlierController(OutlierService outlierService) {
        this.outlierService = outlierService;
    }

    @GetMapping
    @PreAuthorize("hasRole('MANAGER')")
    @Operation(summary = "Members of my team with attendance anomalies, each with readable reasons")
    public OutlierService.TeamOutliers list(CurrentUser user, @PathVariable UUID teamId) {
        return outlierService.forTeam(user, teamId);
    }
}

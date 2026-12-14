package com.hybridtrack.org;

import com.hybridtrack.common.security.CurrentUser;
import com.hybridtrack.office.Office;
import com.hybridtrack.office.OfficeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me")
@Tag(name = "Profile")
public class MeController {

    public record TeamRef(UUID id, String name) {
    }

    public record OfficeRef(UUID id, String name, String timezone) {
    }

    public record MeResponse(UUID id, String email, String fullName, Role role, TeamRef team,
                             OfficeRef homeOffice, List<TeamRef> managedTeams) {
    }

    private final OrgService orgService;
    private final OfficeService officeService;

    public MeController(OrgService orgService, OfficeService officeService) {
        this.orgService = orgService;
        this.officeService = officeService;
    }

    @GetMapping
    @Operation(summary = "Current user's profile, team, home office and managed teams")
    public MeResponse me(CurrentUser currentUser) {
        User user = orgService.getUser(currentUser.id());
        TeamRef team = user.getTeamId() == null ? null
                : new TeamRef(user.getTeamId(), orgService.getTeam(user.getTeamId()).getName());
        Office office = officeService.getOffice(user.getHomeOfficeId());
        List<TeamRef> managed = orgService.teamsManagedBy(user.getId()).stream()
                .map(t -> new TeamRef(t.getId(), t.getName()))
                .toList();
        return new MeResponse(user.getId(), user.getEmail(), user.getFullName(), user.getRole(), team,
                new OfficeRef(office.getId(), office.getName(), office.getTimezone()), managed);
    }
}

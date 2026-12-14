package com.hybridtrack.org;

import com.hybridtrack.common.error.ApiException;
import com.hybridtrack.common.security.CurrentUser;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Fine-grained data scoping. {@code @PreAuthorize} checks the caller's ROLE; this class checks that the
 * caller may see THIS team or THIS person. Services call it before every read of someone else's data.
 *
 * <ul>
 *   <li>EMPLOYEE: only their own data (enforced by endpoints using the caller's id).</li>
 *   <li>MANAGER: members of teams they manage; never themselves (no self-approval).</li>
 *   <li>LEADERSHIP: organisation-wide aggregates only, never individual records.</li>
 * </ul>
 */
@Component
public class AccessPolicy {

    private final TeamRepository teams;
    private final UserRepository users;

    public AccessPolicy(TeamRepository teams, UserRepository users) {
        this.teams = teams;
        this.users = users;
    }

    public void assertCanManageTeam(CurrentUser viewer, UUID teamId) {
        if (viewer.role() != Role.MANAGER || !teams.existsByIdAndManagerId(teamId, viewer.id())) {
            throw ApiException.forbidden("You can only access teams you manage");
        }
    }

    /** Returns the managed user, after checking the viewer is that user's line manager. */
    public User assertCanManageUser(CurrentUser viewer, UUID userId) {
        if (viewer.id().equals(userId)) {
            throw ApiException.forbidden("You cannot review or approve your own records");
        }
        User user = users.findById(userId).orElseThrow(() -> ApiException.notFound("User"));
        if (user.getTeamId() == null) {
            throw ApiException.forbidden("You can only access members of teams you manage");
        }
        assertCanManageTeam(viewer, user.getTeamId());
        return user;
    }
}

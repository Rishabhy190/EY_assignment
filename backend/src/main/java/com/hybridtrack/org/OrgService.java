package com.hybridtrack.org;

import com.hybridtrack.common.error.ApiException;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read access to users and teams for other features (they never use org repositories directly). */
@Service
@Transactional(readOnly = true)
public class OrgService {

    private final UserRepository users;
    private final TeamRepository teams;

    public OrgService(UserRepository users, TeamRepository teams) {
        this.users = users;
        this.teams = teams;
    }

    public User getUser(UUID id) {
        return users.findById(id).orElseThrow(() -> ApiException.notFound("User"));
    }

    public Team getTeam(UUID id) {
        return teams.findById(id).orElseThrow(() -> ApiException.notFound("Team"));
    }

    public List<User> teamMembers(UUID teamId) {
        return users.findByTeamIdOrderByFullName(teamId);
    }

    public List<Team> teamsManagedBy(UUID managerId) {
        return teams.findByManagerIdOrderByName(managerId);
    }

    public List<Team> allTeams() {
        return teams.findAllByOrderByName();
    }

    /** All users that belong to a team (i.e. the population that attendance analytics cover). */
    public List<User> allTeamMembers() {
        return users.findByTeamIdIsNotNull();
    }

    public List<User> usersWithHomeOffice(UUID officeId) {
        return users.findByHomeOfficeId(officeId);
    }

    public Map<UUID, User> usersById(Collection<UUID> ids) {
        return users.findAllById(ids).stream().collect(Collectors.toMap(User::getId, Function.identity()));
    }
}

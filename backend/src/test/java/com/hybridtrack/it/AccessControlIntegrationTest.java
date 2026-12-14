package com.hybridtrack.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hybridtrack.it.TestFixtures.Actor;
import com.hybridtrack.it.TestFixtures.Org;
import com.hybridtrack.org.Role;
import com.hybridtrack.org.User;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

/** Role checks AND data scoping, proven from the outside. */
class AccessControlIntegrationTest extends AbstractIntegrationTest {

    @Test
    @DisplayName("No token => 401 problem+json")
    void unauthenticatedIsRejected() throws Exception {
        mvc.perform(get("/api/v1/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    @DisplayName("Employee cannot call manager endpoints")
    void employeeCannotUseManagerApis() throws Exception {
        Org org = fixtures.newOrg();
        fixtures.getAs(org.member(), "/api/v1/teams/" + org.team().getId() + "/summary").andExpect(status().isForbidden());
        fixtures.getAs(org.member(), "/api/v1/teams/" + org.team().getId() + "/outliers").andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Manager can read their own team but not another team")
    void managerIsScopedToOwnTeams() throws Exception {
        Org mine = fixtures.newOrg();
        Org other = fixtures.newOrg();
        fixtures.getAs(mine.manager(), "/api/v1/teams/" + mine.team().getId() + "/summary").andExpect(status().isOk());
        fixtures.getAs(mine.manager(), "/api/v1/teams/" + other.team().getId() + "/summary")
                .andExpect(status().isForbidden());
        fixtures.getAs(mine.manager(), "/api/v1/teams/" + other.team().getId() + "/members/"
                + other.member().user().getId() + "/history").andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Leadership sees organisation aggregates but not individual team data")
    void leadershipSeesAggregatesOnly() throws Exception {
        Org org = fixtures.newOrg();
        Actor leader = fixtures.login(fixtures.createUser("leader-" + System.nanoTime(), Role.LEADERSHIP, null));
        fixtures.getAs(leader, "/api/v1/analytics/org/overview").andExpect(status().isOk());
        fixtures.getAs(leader, "/api/v1/analytics/org/teams").andExpect(status().isOk());
        fixtures.getAs(leader, "/api/v1/teams/" + org.team().getId() + "/members").andExpect(status().isForbidden());
        fixtures.getAs(org.manager(), "/api/v1/analytics/org/overview").andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Refresh tokens rotate; replaying a rotated token revokes the whole session family")
    void refreshTokenRotationAndReuseDetection() throws Exception {
        User user = fixtures.createUser("rotator-" + System.nanoTime(), Role.EMPLOYEE, null);
        MvcResult login = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + user.getEmail() + "\",\"password\":\"" + TestFixtures.PASSWORD + "\"}")).andReturn();
        Cookie first = login.getResponse().getCookie("ht_refresh");
        assertThat(first).isNotNull();
        assertThat(first.isHttpOnly()).isTrue();

        MvcResult refreshed = mvc.perform(post("/api/v1/auth/refresh").cookie(first))
                .andExpect(status().isOk()).andReturn();
        Cookie second = refreshed.getResponse().getCookie("ht_refresh");
        assertThat(second.getValue()).isNotEqualTo(first.getValue());

        mvc.perform(post("/api/v1/auth/refresh").cookie(first)).andExpect(status().isUnauthorized()); // replay
        mvc.perform(post("/api/v1/auth/refresh").cookie(second)).andExpect(status().isUnauthorized()); // family revoked
    }

    @Test
    @DisplayName("Five wrong passwords lock the account")
    void lockoutAfterRepeatedFailures() throws Exception {
        User user = fixtures.createUser("victim-" + System.nanoTime(), Role.EMPLOYEE, null);
        String wrong = "{\"email\":\"" + user.getEmail() + "\",\"password\":\"wrong-password\"}";
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(wrong))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.detail").value("Invalid email or password"));
        }
        String right = "{\"email\":\"" + user.getEmail() + "\",\"password\":\"" + TestFixtures.PASSWORD + "\"}";
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(right))
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));
    }
}

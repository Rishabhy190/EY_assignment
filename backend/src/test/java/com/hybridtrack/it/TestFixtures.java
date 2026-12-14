package com.hybridtrack.it;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hybridtrack.org.Role;
import com.hybridtrack.org.Team;
import com.hybridtrack.org.TeamRepository;
import com.hybridtrack.org.User;
import com.hybridtrack.org.UserRepository;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;
import java.time.Clock;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

/** Builds users/teams and drives the API the way the PWA does (login, device key, signed pings). */
@Component
class TestFixtures {

    static final UUID BENGALURU = UUID.fromString("0f000000-0000-0000-0000-000000000001");
    static final double BLR_LAT = 12.9352;
    static final double BLR_LNG = 77.6245;
    static final String BLR_OFFICE_IP = "203.0.113.10";
    static final String HOME_IP = "192.0.2.50";
    static final String MOBILE_IP = "192.0.2.80";
    static final String PASSWORD = "Correct-Horse-1";

    /** A logged-in user with a registered device key. */
    record Actor(User user, String token, KeyPair keys, UUID deviceId) {
    }

    record Org(Team team, Actor manager, Actor member) {
    }

    private final MockMvc mvc;
    private final ObjectMapper json;
    private final UserRepository users;
    private final TeamRepository teams;
    private final PasswordEncoder passwordEncoder;
    private final TransactionTemplate tx;
    private final Clock clock;

    TestFixtures(MockMvc mvc, ObjectMapper json, UserRepository users, TeamRepository teams,
                 PasswordEncoder passwordEncoder, TransactionTemplate tx, Clock clock) {
        this.mvc = mvc;
        this.json = json;
        this.users = users;
        this.teams = teams;
        this.passwordEncoder = passwordEncoder;
        this.tx = tx;
        this.clock = clock;
    }

    /** A fresh team (unique names) with a manager and one member; both logged in with devices. */
    Org newOrg() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        User manager = createUser("manager-" + suffix, Role.MANAGER, null);
        Team team = tx.execute(s -> teams.save(new Team("Team " + suffix, manager.getId())));
        User member = createUser("member-" + suffix, Role.EMPLOYEE, team.getId());
        return new Org(team, withDevice(login(manager)), withDevice(login(member)));
    }

    User createUser(String name, Role role, UUID teamId) {
        return tx.execute(s -> users.save(new User(name + "@test.dev", passwordEncoder.encode(PASSWORD), name, role,
                teamId, BENGALURU, clock.instant())));
    }

    Actor login(User user) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + user.getEmail() + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andReturn();
        String token = json.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
        return new Actor(user, token, null, null);
    }

    Actor withDevice(Actor actor) throws Exception {
        KeyPair keys = newKeyPair();
        JsonNode device = registerDevice(actor.token(), keys, "install-" + UUID.randomUUID());
        return new Actor(actor.user(), actor.token(), keys, UUID.fromString(device.get("id").asText()));
    }

    JsonNode registerDevice(String token, KeyPair keys, String installationId) throws Exception {
        String body = json.writeValueAsString(Map.of(
                "publicKey", Base64.getEncoder().encodeToString(keys.getPublic().getEncoded()),
                "installationId", installationId,
                "label", "Test phone"));
        MvcResult result = mvc.perform(post("/api/v1/devices").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();
        return json.readTree(result.getResponse().getContentAsString());
    }

    String challenge(Actor actor) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/attendance/challenge").header("Authorization", "Bearer " + actor.token()))
                .andReturn();
        return json.readTree(result.getResponse().getContentAsString()).get("nonce").asText();
    }

    /** The exact JSON body the PWA would send (a fresh nonce each time). */
    String pingBody(Actor actor, String action, double lat, double lng, double accuracy) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("action", action);
        body.put("nonce", challenge(actor));
        body.put("deviceId", actor.deviceId().toString());
        body.put("latitude", lat);
        body.put("longitude", lng);
        body.put("accuracyM", accuracy);
        body.put("clientTimestamp", clock.millis());
        return json.writeValueAsString(body);
    }

    ResultActions sendPing(Actor actor, String body, String signature, String clientIp) throws Exception {
        MockHttpServletRequestBuilder request = post("/api/v1/attendance/ping")
                .header("Authorization", "Bearer " + actor.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .with(r -> {
                    r.setRemoteAddr(clientIp);
                    return r;
                });
        if (signature != null) {
            request.header("X-Device-Signature", signature);
        }
        return mvc.perform(request);
    }

    /** Sign + send in one go, like the PWA. */
    ResultActions ping(Actor actor, String action, double lat, double lng, String clientIp) throws Exception {
        String body = pingBody(actor, action, lat, lng, 15);
        return sendPing(actor, body, sign(actor.keys(), body), clientIp);
    }

    ResultActions getAs(Actor actor, String url) throws Exception {
        return mvc.perform(get(url).header("Authorization", "Bearer " + actor.token()));
    }

    ResultActions postAs(Actor actor, String url, String jsonBody) throws Exception {
        return mvc.perform(post(url).header("Authorization", "Bearer " + actor.token())
                .contentType(MediaType.APPLICATION_JSON).content(jsonBody));
    }

    JsonNode read(ResultActions actions) throws Exception {
        return json.readTree(actions.andReturn().getResponse().getContentAsString());
    }

    static KeyPair newKeyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        return generator.generateKeyPair();
    }

    /** Same algorithm and encoding as WebCrypto: ECDSA P-256 / SHA-256, IEEE P1363 (r||s). */
    static String sign(KeyPair keys, String body) throws Exception {
        Signature signer = Signature.getInstance("SHA256withECDSAinP1363Format");
        signer.initSign(keys.getPrivate());
        signer.update(body.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(signer.sign());
    }
}

package com.hybridtrack.attendance;

import com.hybridtrack.common.security.ClientIpResolver;
import com.hybridtrack.common.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/attendance")
@Tag(name = "Attendance")
public class AttendanceController {

    private final AttendanceService attendanceService;
    private final AttendanceQueryService queryService;
    private final ClientIpResolver clientIpResolver;

    public AttendanceController(AttendanceService attendanceService, AttendanceQueryService queryService,
                                ClientIpResolver clientIpResolver) {
        this.attendanceService = attendanceService;
        this.queryService = queryService;
        this.clientIpResolver = clientIpResolver;
    }

    @PostMapping("/challenge")
    @Operation(summary = "Get a single-use nonce (valid 60 s) to include in the next signed ping")
    public AttendanceService.ChallengeResponse challenge(CurrentUser user) {
        return attendanceService.issueChallenge(user);
    }

    /**
     * The body is taken as a raw string because the device signature covers its exact bytes;
     * it is parsed and validated only after the signature has been checked.
     */
    @PostMapping(value = "/ping", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Signed location ping: PRESENCE (auto check-in/out), START_WFH or END_DAY",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
                    schema = @Schema(implementation = AttendanceService.PingRequest.class))))
    public AttendanceService.PingResult ping(CurrentUser user, @RequestBody String rawBody,
                                             @RequestHeader(value = AttendanceService.SIGNATURE_HEADER, required = false)
                                             String signature,
                                             HttpServletRequest request) {
        return attendanceService.ping(user, rawBody, signature, clientIpResolver.resolve(request));
    }

    @GetMapping("/me/today")
    @Operation(summary = "My live status for today")
    public AttendanceQueryService.TodayView today(CurrentUser user) {
        return queryService.today(user);
    }

    @GetMapping("/me/events")
    @Operation(summary = "Everything recorded about my recent pings (transparency: no coordinates are stored)")
    public List<AttendanceQueryService.EventView> events(CurrentUser user) {
        return queryService.recentEvents(user);
    }
}

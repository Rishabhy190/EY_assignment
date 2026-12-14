package com.hybridtrack.demo;

import com.hybridtrack.common.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Simulator support. The controller does not even exist unless demo mode is enabled. */
@RestController
@RequestMapping("/api/v1/demo")
@ConditionalOnProperty(prefix = "hybridtrack.demo", name = "enabled", havingValue = "true")
@Tag(name = "Demo (simulator)")
public class DemoController {

    private final DemoService demoService;

    public DemoController(DemoService demoService) {
        this.demoService = demoService;
    }

    @GetMapping("/scenarios")
    @Operation(summary = "Location + network presets for the simulator, each with the expected outcome")
    public List<DemoService.Scenario> scenarios() {
        return demoService.scenarios();
    }

    @PostMapping("/reset-my-day")
    @Operation(summary = "Delete my attendance for today so a scenario can be replayed")
    public ResponseEntity<Void> resetMyDay(CurrentUser user) {
        demoService.resetToday(user);
        return ResponseEntity.noContent().build();
    }
}

package com.hybridtrack.office;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/offices")
@Tag(name = "Offices")
public class OfficeController {

    /** Network ranges are deliberately NOT exposed: clients get only what they need for UI hints. */
    public record OfficeResponse(UUID id, String name, double latitude, double longitude, int radiusM,
                                 String timezone, LocalTime workStart, int capacity) {
        static OfficeResponse from(Office o) {
            return new OfficeResponse(o.getId(), o.getName(), o.getLatitude(), o.getLongitude(), o.getRadiusM(),
                    o.getTimezone(), o.getWorkStart(), o.getCapacity());
        }
    }

    private final OfficeService officeService;

    public OfficeController(OfficeService officeService) {
        this.officeService = officeService;
    }

    @GetMapping
    @Operation(summary = "List offices and their geofences (UI hints only; the server decides presence)")
    public List<OfficeResponse> list() {
        return officeService.allOffices().stream().map(OfficeResponse::from).toList();
    }
}

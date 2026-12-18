package com.blanketrun.location;

import com.blanketrun.auth.AuthenticatedUser;
import com.blanketrun.common.ApiResponse;
import com.blanketrun.location.dto.NearbyMapResponse;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/map")
@Validated
public class MapController {

    private final LocationService locationService;

    public MapController(LocationService locationService) {
        this.locationService = locationService;
    }

    @GetMapping("/nearby")
    public ResponseEntity<ApiResponse<NearbyMapResponse>> getNearby(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(required = false) @DecimalMin("-90.0") @DecimalMax("90.0") Double lat,
            @RequestParam(required = false) @DecimalMin("-180.0") @DecimalMax("180.0") Double lng,
            @RequestParam(defaultValue = "25.0") @DecimalMin("0.1") @DecimalMax("500.0") double radiusKm,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Nearby community activity retrieved",
                locationService.findNearby(currentUser.userId(), lat, lng, radiusKm, page, size)));
    }
}

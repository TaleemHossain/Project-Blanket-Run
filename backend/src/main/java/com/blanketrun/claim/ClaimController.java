package com.blanketrun.claim;

import com.blanketrun.auth.AuthenticatedUser;
import com.blanketrun.claim.dto.ClaimResponse;
import com.blanketrun.claim.dto.CreateClaimDto;
import com.blanketrun.common.ApiResponse;
import com.blanketrun.delivery.dto.VerifyCodeDto;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class ClaimController {

    private final ClaimService claimService;

    public ClaimController(ClaimService claimService) {
        this.claimService = claimService;
    }

    @PostMapping("/inventory/{inventoryId}/claim")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<ApiResponse<ClaimResponse>> submitClaim(
            @PathVariable String inventoryId,
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody CreateClaimDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Claim request sent to the volunteer",
                        claimService.submitClaim(inventoryId, currentUser.userId(), dto)));
    }

    @PostMapping("/claims/{claimId}/approve")
    @PreAuthorize("hasRole('VOLUNTEER')")
    public ResponseEntity<ApiResponse<ClaimResponse>> approveClaim(
            @PathVariable String claimId,
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Claim approved and delivery code generated",
                claimService.approveClaim(claimId, currentUser.userId())));
    }

    @PostMapping("/claims/{claimId}/reject")
    @PreAuthorize("hasRole('VOLUNTEER')")
    public ResponseEntity<ApiResponse<ClaimResponse>> rejectClaim(
            @PathVariable String claimId,
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Claim rejected",
                claimService.rejectClaim(claimId, currentUser.userId())));
    }

    @PostMapping("/claims/{claimId}/withdraw")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<ApiResponse<ClaimResponse>> withdrawClaim(
            @PathVariable String claimId,
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Claim withdrawn",
                claimService.withdrawClaim(claimId, currentUser.userId())));
    }

    @PostMapping("/claims/{claimId}/deliver")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<ApiResponse<ClaimResponse>> markClaimDelivered(
            @PathVariable String claimId,
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Claim delivery marked as completed",
                claimService.markClaimDelivered(claimId, currentUser.userId())));
    }

    @PostMapping("/claims/{claimId}/verify")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<ApiResponse<ClaimResponse>> verifyClaim(
            @PathVariable String claimId,
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody VerifyCodeDto dto) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Claim delivery verified and marked as completed",
                claimService.verifyClaimDelivery(claimId, currentUser.userId(), dto)));
    }

    @GetMapping("/claims/my")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<ApiResponse<List<ClaimResponse>>> getMyClaims(
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Organizer claims retrieved",
                claimService.getMyClaims(currentUser.userId())));
    }

    @GetMapping("/claims/incoming")
    @PreAuthorize("hasRole('VOLUNTEER')")
    public ResponseEntity<ApiResponse<List<ClaimResponse>>> getIncomingClaims(
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Incoming claims retrieved",
                claimService.getIncomingClaims(currentUser.userId())));
    }
}

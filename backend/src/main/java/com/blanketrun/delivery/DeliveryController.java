package com.blanketrun.delivery;

import com.blanketrun.auth.AuthenticatedUser;
import com.blanketrun.common.ApiResponse;
import com.blanketrun.delivery.dto.AcceptRequestDto;
import com.blanketrun.delivery.dto.DeliveryResponse;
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
public class DeliveryController {

    private final DeliveryService deliveryService;

    public DeliveryController(DeliveryService deliveryService) {
        this.deliveryService = deliveryService;
    }

    @PostMapping("/requests/{requestId}/accept")
    @PreAuthorize("hasRole('VOLUNTEER')")
    public ResponseEntity<ApiResponse<DeliveryResponse>> acceptRequest(
            @PathVariable String requestId,
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody AcceptRequestDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Offer accepted and delivery code generated",
                        deliveryService.acceptRequest(requestId, currentUser.userId(), dto)));
    }

    @GetMapping("/deliveries/my")
    @PreAuthorize("hasRole('VOLUNTEER')")
    public ResponseEntity<ApiResponse<List<DeliveryResponse>>> getMyDeliveries(
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Volunteer deliveries retrieved",
                deliveryService.getMyDeliveries(currentUser.userId())));
    }

    @GetMapping("/deliveries/ongoing")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<ApiResponse<List<DeliveryResponse>>> getOngoingDeliveries(
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Ongoing deliveries retrieved",
                deliveryService.getOngoingForOrganizer(currentUser.userId())));
    }

    @PostMapping("/deliveries/{deliveryId}/approve")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<ApiResponse<DeliveryResponse>> approveOffer(
            @PathVariable String deliveryId,
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Offer approved and delivery code generated",
                deliveryService.approveOffer(deliveryId, currentUser.userId())));
    }

    @PostMapping("/deliveries/{deliveryId}/reject")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<ApiResponse<DeliveryResponse>> rejectOffer(
            @PathVariable String deliveryId,
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Offer declined",
                deliveryService.rejectOffer(deliveryId, currentUser.userId())));
    }

    @PostMapping("/deliveries/{deliveryId}/deliver")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<ApiResponse<DeliveryResponse>> markDelivered(
            @PathVariable String deliveryId,
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Delivery marked as completed",
                deliveryService.markDelivered(deliveryId, currentUser.userId())));
    }

    @PostMapping("/deliveries/{deliveryId}/verify")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<ApiResponse<DeliveryResponse>> verifyDelivery(
            @PathVariable String deliveryId,
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody VerifyCodeDto dto) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Delivery verified and marked as completed",
                deliveryService.verifyDelivery(deliveryId, currentUser.userId(), dto)));
    }

    @PostMapping("/deliveries/{deliveryId}/withdraw")
    @PreAuthorize("hasRole('VOLUNTEER')")
    public ResponseEntity<ApiResponse<DeliveryResponse>> withdrawDelivery(
            @PathVariable String deliveryId,
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Delivery offer withdrawn and quantity restored",
                deliveryService.withdrawDelivery(deliveryId, currentUser.userId())));
    }
}

package com.blanketrun.request;

import com.blanketrun.auth.AuthenticatedUser;
import com.blanketrun.common.ApiResponse;
import com.blanketrun.request.dto.CreateRequestDto;
import com.blanketrun.request.dto.CreateRequestResponse;
import com.blanketrun.request.dto.RequestResponse;
import com.blanketrun.request.dto.UpdateRequestDto;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/requests")
public class RequestController {

    private final RequestService requestService;

    public RequestController(RequestService requestService) {
        this.requestService = requestService;
    }

    @PostMapping
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<ApiResponse<CreateRequestResponse>> createRequest(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody CreateRequestDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Request posted for nearby volunteers",
                        requestService.createRequest(currentUser.userId(), dto)));
    }

    @GetMapping("/pending")
    public ResponseEntity<ApiResponse<List<RequestResponse>>> getPendingRequests(
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Pending requests retrieved",
                requestService.getPendingRequests(currentUser.userId())));
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<ApiResponse<List<RequestResponse>>> getMyRequests(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Organizer requests retrieved",
                requestService.getMyRequests(currentUser.userId(), status)));
    }

    @GetMapping("/{requestId}")
    public ResponseEntity<ApiResponse<RequestResponse>> getRequestById(
            @PathVariable String requestId,
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Request details retrieved",
                requestService.getRequestById(requestId, currentUser.userId())));
    }

    @PutMapping("/{requestId}")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<ApiResponse<RequestResponse>> editRequest(
            @PathVariable String requestId,
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody UpdateRequestDto dto) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Request updated",
                requestService.editRequest(requestId, currentUser.userId(), dto)));
    }

    @DeleteMapping("/{requestId}")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<ApiResponse<RequestResponse>> cancelRequest(
            @PathVariable String requestId,
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Request cancelled",
                requestService.cancelRequest(requestId, currentUser.userId())));
    }
}

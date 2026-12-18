package com.blanketrun.user;

import com.blanketrun.auth.AuthenticatedUser;
import com.blanketrun.common.ApiResponse;
import com.blanketrun.user.dto.UpdateLocationRequest;
import com.blanketrun.user.dto.UpdateProfileRequest;
import com.blanketrun.user.dto.UserProfileResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserProfileResponse>> getMyProfile(
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Profile retrieved",
                userService.getProfile(currentUser.userId(), currentUser.userId())));
    }

    @PutMapping("/me")
    public ResponseEntity<ApiResponse<UserProfileResponse>> updateMyProfile(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody UpdateProfileRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Profile updated",
                userService.updateProfile(currentUser.userId(), currentUser.userId(), request)));
    }

    @PatchMapping("/me/location")
    public ResponseEntity<ApiResponse<UserProfileResponse>> updateMyLocation(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody UpdateLocationRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Location updated",
                userService.updateLocation(currentUser.userId(), request)));
    }

    @GetMapping("/{userId}")
    public ResponseEntity<ApiResponse<UserProfileResponse>> getProfileById(
            @PathVariable String userId,
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Profile retrieved",
                userService.getProfile(userId, currentUser.userId())));
    }

    @PutMapping("/{userId}")
    public ResponseEntity<ApiResponse<UserProfileResponse>> updateProfileById(
            @PathVariable String userId,
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody UpdateProfileRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Profile updated",
                userService.updateProfile(userId, currentUser.userId(), request)));
    }
}

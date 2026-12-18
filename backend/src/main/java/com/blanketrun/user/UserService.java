package com.blanketrun.user;

import com.blanketrun.auth.LocalAuthProvider;
import com.blanketrun.common.ForbiddenException;
import com.blanketrun.common.GeohashUtil;
import com.blanketrun.common.ResourceNotFoundException;
import com.blanketrun.user.dto.UpdateLocationRequest;
import com.blanketrun.user.dto.UpdateProfileRequest;
import com.blanketrun.user.dto.UserProfileResponse;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Instant;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public UserProfileResponse getProfile(String targetUserId, String currentUserId) {
        if (!targetUserId.equals(currentUserId)) {
            throw new ForbiddenException("You can only view your own private profile");
        }
        User user = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return UserProfileResponse.from(user);
    }

    public UserProfileResponse updateProfile(String targetUserId, String currentUserId, UpdateProfileRequest request) {
        if (!targetUserId.equals(currentUserId)) {
            throw new ForbiddenException("You can only modify your own profile");
        }
        User user = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        user.setName(request.name().trim());
        user.setInitials(LocalAuthProvider.computeInitials(request.name()));
        user.setPhone(request.phone().trim());
        user.setLocation(request.location().trim());
        if (request.profileImageUrl() != null) {
            user.setProfileImageUrl(request.profileImageUrl());
        }
        user.setUpdatedAt(Instant.now().toString());

        userRepository.save(user);
        return UserProfileResponse.from(user);
    }

    public UserProfileResponse updateLocation(String currentUserId, UpdateLocationRequest request) {
        User user = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        user.setLatitude(request.latitude());
        user.setLongitude(request.longitude());
        user.setGeohash4(GeohashUtil.encode(request.latitude(), request.longitude(), 4));
        if (StringUtils.hasText(request.location())) {
            user.setLocation(request.location().trim());
        }
        user.setUpdatedAt(Instant.now().toString());

        userRepository.save(user);
        return UserProfileResponse.from(user);
    }
}

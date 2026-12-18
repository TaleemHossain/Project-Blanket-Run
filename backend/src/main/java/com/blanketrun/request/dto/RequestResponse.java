package com.blanketrun.request.dto;

import com.blanketrun.common.GeoUtils;
import com.blanketrun.request.ResourceRequest;

import java.util.List;

public record RequestResponse(
        String id,
        String organizerId,
        String title,
        String org,
        Integer amount,
        Integer original,
        String distance,
        String address,
        Double latitude,
        Double longitude,
        String note,
        String initials,
        String color,
        String phone,
        String contactEmail,
        List<String> imageUrls,
        String status,
        String createdAt,
        String updatedAt
) {
    public static RequestResponse from(ResourceRequest r, Double viewerLat, Double viewerLng) {
        return new RequestResponse(
                r.getRequestId(),
                r.getOrganizerId(),
                r.getTitle(),
                r.getOrg(),
                r.getAmount(),
                r.getOriginal(),
                GeoUtils.formatMiles(viewerLat, viewerLng, r.getLatitude(), r.getLongitude()),
                r.getAddress(),
                r.getLatitude(),
                r.getLongitude(),
                r.getNote(),
                r.getInitials(),
                r.getColor(),
                r.getPhone(),
                r.getContactEmail(),
                r.getImageUrls() != null ? r.getImageUrls() : List.of(),
                r.getStatus(),
                r.getCreatedAt(),
                r.getUpdatedAt()
        );
    }
}

package com.blanketrun.inventory.dto;

import com.blanketrun.common.GeoUtils;
import com.blanketrun.inventory.InventoryItem;

import java.util.List;

public record InventoryResponse(
        String id,
        String volunteerId,
        String title,
        Integer amount,
        String unit,
        String note,
        String location,
        String distance,
        Double latitude,
        Double longitude,
        String phone,
        String email,
        String icon,
        List<String> imageUrls,
        String status,
        String createdAt,
        String updatedAt
) {
    public static InventoryResponse from(InventoryItem item, Double viewerLat, Double viewerLng) {
        return new InventoryResponse(
                item.getInventoryId(),
                item.getVolunteerId(),
                item.getTitle(),
                item.getAmount(),
                item.getUnit(),
                item.getNote(),
                item.getLocation(),
                GeoUtils.formatMiles(viewerLat, viewerLng, item.getLatitude(), item.getLongitude()),
                item.getLatitude(),
                item.getLongitude(),
                item.getPhone(),
                item.getEmail(),
                item.getIcon(),
                item.getImageUrls() != null ? item.getImageUrls() : List.of(),
                item.getStatus(),
                item.getCreatedAt(),
                item.getUpdatedAt()
        );
    }
}

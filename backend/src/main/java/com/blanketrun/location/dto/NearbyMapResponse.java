package com.blanketrun.location.dto;

import com.blanketrun.inventory.dto.InventoryResponse;
import com.blanketrun.request.dto.RequestResponse;

import java.util.List;

public record NearbyMapResponse(
        double centerLat,
        double centerLng,
        double radiusKm,
        List<NearbyUserPin> volunteers,
        List<NearbyUserPin> organizers,
        List<RequestResponse> requests,
        List<InventoryResponse> inventory
) {
    public record NearbyUserPin(
            String userId,
            String name,
            String initials,
            String role,
            String location,
            Double latitude,
            Double longitude,
            String distance,
            double distanceKm
    ) {
    }
}

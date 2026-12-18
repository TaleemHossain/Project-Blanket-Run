package com.blanketrun.delivery.dto;

import com.blanketrun.delivery.Delivery;
import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record DeliveryResponse(
        String id,
        String deliveryId,
        String requestId,
        String organizerId,
        String volunteerId,
        String volunteerName,
        String volunteerPhone,
        String volunteerLocation,
        String title,
        String org,
        Integer amount,
        Integer remainingRequestAmount,
        String status,
        String code,
        String expiresAt,
        String verifiedAt,
        String createdAt
) {
    public static DeliveryResponse from(Delivery d, String plaintextCode, Integer remainingRequestAmount) {
        return new DeliveryResponse(
                d.getDeliveryId(),
                d.getDeliveryId(),
                d.getRequestId(),
                d.getOrganizerId(),
                d.getVolunteerId(),
                d.getVolunteerName(),
                d.getVolunteerPhone(),
                d.getVolunteerLocation(),
                d.getTitle(),
                d.getOrg(),
                d.getAmount(),
                remainingRequestAmount,
                d.getStatus(),
                plaintextCode,
                d.getExpiresAt(),
                d.getVerifiedAt(),
                d.getCreatedAt()
        );
    }
}

package com.blanketrun.claim.dto;

import com.blanketrun.claim.InventoryClaim;
import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ClaimResponse(
        String id,
        String claimId,
        String inventoryId,
        String organizerId,
        String volunteerId,
        String title,
        Integer amount,
        String status,
        String code,
        String expiresAt,
        String verifiedAt,
        String createdAt
) {
    public static ClaimResponse from(InventoryClaim claim, String plaintextCode) {
        return new ClaimResponse(
                claim.getClaimId(),
                claim.getClaimId(),
                claim.getInventoryId(),
                claim.getOrganizerId(),
                claim.getVolunteerId(),
                claim.getTitle(),
                claim.getAmount(),
                claim.getStatus(),
                plaintextCode,
                claim.getExpiresAt(),
                claim.getVerifiedAt(),
                claim.getCreatedAt()
        );
    }
}

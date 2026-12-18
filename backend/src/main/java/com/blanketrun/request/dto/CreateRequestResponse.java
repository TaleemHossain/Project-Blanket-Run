package com.blanketrun.request.dto;

/**
 * Returned only to the owning organizer upon request creation, including the private reference PIN once.
 */
public record CreateRequestResponse(
        RequestResponse request,
        String privateReferenceCode
) {
}

package com.blanketrun.claim;

import java.util.List;
import java.util.Optional;

public interface ClaimRepository {

    InventoryClaim save(InventoryClaim claim);

    Optional<InventoryClaim> findById(String claimId);

    List<InventoryClaim> findByOrganizerId(String organizerId);

    List<InventoryClaim> findByVolunteerId(String volunteerId);

    List<InventoryClaim> findExpiredByStatus(String status, String cutoffIsoTimestamp);
}

package com.blanketrun.request;

import java.util.List;
import java.util.Optional;

public interface RequestRepository {

    ResourceRequest save(ResourceRequest request);

    Optional<ResourceRequest> findById(String requestId);

    List<ResourceRequest> findByOrganizerId(String organizerId);

    List<ResourceRequest> findByStatus(String status);

    List<ResourceRequest> findByGeohash4(String geohash4);
}

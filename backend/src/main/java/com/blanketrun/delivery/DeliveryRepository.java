package com.blanketrun.delivery;

import java.util.List;
import java.util.Optional;

public interface DeliveryRepository {

    Delivery save(Delivery delivery);

    Optional<Delivery> findById(String deliveryId);

    List<Delivery> findByVolunteerId(String volunteerId);

    List<Delivery> findByOrganizerIdAndStatus(String organizerId, String status);

    List<Delivery> findExpiredByStatus(String status, String cutoffIsoTimestamp);
}

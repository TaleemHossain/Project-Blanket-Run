package com.blanketrun.inventory;

import java.util.List;
import java.util.Optional;

public interface InventoryRepository {

    InventoryItem save(InventoryItem item);

    Optional<InventoryItem> findById(String inventoryId);

    List<InventoryItem> findByVolunteerId(String volunteerId);

    List<InventoryItem> findByStatus(String status);

    List<InventoryItem> findByGeohash4(String geohash4);

    void deleteById(String inventoryId);
}

package com.blanketrun.inventory;

import com.blanketrun.common.ForbiddenException;
import com.blanketrun.common.GeohashUtil;
import com.blanketrun.common.ResourceNotFoundException;
import com.blanketrun.inventory.dto.CreateInventoryDto;
import com.blanketrun.inventory.dto.InventoryResponse;
import com.blanketrun.inventory.dto.UpdateInventoryDto;
import com.blanketrun.storage.StorageService;
import com.blanketrun.user.User;
import com.blanketrun.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class InventoryService {

    private final InventoryRepository inventoryRepository;
    private final UserRepository userRepository;
    private final StorageService storageService;

    public InventoryService(
            InventoryRepository inventoryRepository,
            UserRepository userRepository,
            StorageService storageService
    ) {
        this.inventoryRepository = inventoryRepository;
        this.userRepository = userRepository;
        this.storageService = storageService;
    }

    public InventoryResponse addInventory(String volunteerId, CreateInventoryDto dto) {
        User volunteer = userRepository.findById(volunteerId)
                .orElseThrow(() -> new ResourceNotFoundException("Volunteer not found"));

        storageService.validateAndVerifyOwnedKeys(volunteerId, "inventory", dto.imageUrls());

        String now = Instant.now().toString();
        double lat = dto.latitude() != null ? dto.latitude()
                : (volunteer.getLatitude() != null ? volunteer.getLatitude() : 45.5152);
        double lng = dto.longitude() != null ? dto.longitude()
                : (volunteer.getLongitude() != null ? volunteer.getLongitude() : -122.6784);

        InventoryItem item = new InventoryItem();
        item.setInventoryId("inv_" + UUID.randomUUID());
        item.setVolunteerId(volunteerId);
        item.setTitle(dto.title().trim());
        item.setAmount(dto.amount());
        item.setUnit(StringUtils.hasText(dto.unit()) ? dto.unit().trim() : "items");
        item.setNote(StringUtils.hasText(dto.note()) ? dto.note().trim() : "Available to share with the community.");
        item.setLocation(StringUtils.hasText(dto.location()) ? dto.location().trim() : volunteer.getLocation());
        item.setLatitude(lat);
        item.setLongitude(lng);
        item.setGeohash4(GeohashUtil.encode(lat, lng, 4));
        item.setPhone(StringUtils.hasText(dto.phone()) ? dto.phone().trim() : volunteer.getPhone());
        item.setEmail(StringUtils.hasText(dto.email()) ? dto.email().trim() : volunteer.getEmail());
        item.setIcon(StringUtils.hasText(dto.icon()) ? dto.icon().trim() : "▰");
        item.setImageUrls(dto.imageUrls() != null ? List.copyOf(dto.imageUrls()) : List.of());
        item.setStatus("ACTIVE");
        item.setCreatedAt(now);
        item.setUpdatedAt(now);

        inventoryRepository.save(item);
        return InventoryResponse.from(item, lat, lng);
    }

    public InventoryResponse updateInventory(String inventoryId, String volunteerId, UpdateInventoryDto dto) {
        InventoryItem item = inventoryRepository.findById(inventoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory item not found"));

        if (!item.getVolunteerId().equals(volunteerId)) {
            throw new ForbiddenException("You can only edit your own inventory items");
        }
        if ("DELETED".equals(item.getStatus())) {
            throw new ResourceNotFoundException("Inventory item has been deleted");
        }

        item.setTitle(dto.title().trim());
        if (dto.amount() != null) {
            item.setAmount(dto.amount());
            item.setStatus(dto.amount() > 0 ? "ACTIVE" : "DEPLETED");
        }
        if (StringUtils.hasText(dto.unit())) {
            item.setUnit(dto.unit().trim());
        }
        if (dto.note() != null) {
            item.setNote(dto.note().trim());
        }
        if (StringUtils.hasText(dto.location())) {
            item.setLocation(dto.location().trim());
        }
        if (dto.latitude() != null && dto.longitude() != null) {
            item.setLatitude(dto.latitude());
            item.setLongitude(dto.longitude());
            item.setGeohash4(GeohashUtil.encode(dto.latitude(), dto.longitude(), 4));
        }
        if (StringUtils.hasText(dto.phone())) {
            item.setPhone(dto.phone().trim());
        }
        if (StringUtils.hasText(dto.email())) {
            item.setEmail(dto.email().trim());
        }
        if (StringUtils.hasText(dto.icon())) {
            item.setIcon(dto.icon().trim());
        }
        if (dto.imageUrls() != null) {
            storageService.validateAndVerifyOwnedKeys(volunteerId, "inventory", dto.imageUrls());
            item.setImageUrls(List.copyOf(dto.imageUrls()));
        }
        item.setUpdatedAt(Instant.now().toString());

        inventoryRepository.save(item);
        return InventoryResponse.from(item, null, null);
    }

    public void deleteInventory(String inventoryId, String volunteerId) {
        InventoryItem item = inventoryRepository.findById(inventoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory item not found"));

        if (!item.getVolunteerId().equals(volunteerId)) {
            throw new ForbiddenException("You can only delete your own inventory items");
        }

        item.setStatus("DELETED");
        item.setUpdatedAt(Instant.now().toString());
        inventoryRepository.save(item);
    }

    public List<InventoryResponse> getMyInventory(String volunteerId) {
        return inventoryRepository.findByVolunteerId(volunteerId).stream()
                .filter(item -> !"DELETED".equals(item.getStatus()))
                .map(item -> InventoryResponse.from(item, null, null))
                .toList();
    }

    public List<InventoryResponse> getNearbyInventory(String viewerId) {
        User viewer = userRepository.findById(viewerId).orElse(null);
        Double lat = viewer != null ? viewer.getLatitude() : null;
        Double lng = viewer != null ? viewer.getLongitude() : null;

        return inventoryRepository.findByStatus("ACTIVE").stream()
                .filter(item -> item.getAmount() != null && item.getAmount() > 0)
                .map(item -> InventoryResponse.from(item, lat, lng))
                .toList();
    }

    public InventoryResponse getById(String inventoryId, String viewerId) {
        InventoryItem item = inventoryRepository.findById(inventoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory item not found"));
        if ("DELETED".equals(item.getStatus())) {
            throw new ResourceNotFoundException("Inventory item not found");
        }
        User viewer = userRepository.findById(viewerId).orElse(null);
        Double lat = viewer != null ? viewer.getLatitude() : null;
        Double lng = viewer != null ? viewer.getLongitude() : null;
        return InventoryResponse.from(item, lat, lng);
    }
}

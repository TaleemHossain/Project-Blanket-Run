package com.blanketrun.inventory;

import com.blanketrun.auth.AuthenticatedUser;
import com.blanketrun.common.ApiResponse;
import com.blanketrun.inventory.dto.CreateInventoryDto;
import com.blanketrun.inventory.dto.InventoryResponse;
import com.blanketrun.inventory.dto.UpdateInventoryDto;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/inventory")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @PostMapping
    @PreAuthorize("hasRole('VOLUNTEER')")
    public ResponseEntity<ApiResponse<InventoryResponse>> addInventory(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody CreateInventoryDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Item added to your inventory",
                        inventoryService.addInventory(currentUser.userId(), dto)));
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('VOLUNTEER')")
    public ResponseEntity<ApiResponse<List<InventoryResponse>>> getMyInventory(
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Volunteer inventory retrieved",
                inventoryService.getMyInventory(currentUser.userId())));
    }

    @GetMapping("/nearby")
    public ResponseEntity<ApiResponse<List<InventoryResponse>>> getNearbyInventory(
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Available inventory retrieved",
                inventoryService.getNearbyInventory(currentUser.userId())));
    }

    @GetMapping("/{inventoryId}")
    public ResponseEntity<ApiResponse<InventoryResponse>> getInventoryById(
            @PathVariable String inventoryId,
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Inventory item retrieved",
                inventoryService.getById(inventoryId, currentUser.userId())));
    }

    @PutMapping("/{inventoryId}")
    @PreAuthorize("hasRole('VOLUNTEER')")
    public ResponseEntity<ApiResponse<InventoryResponse>> updateInventory(
            @PathVariable String inventoryId,
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody UpdateInventoryDto dto) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Inventory item updated",
                inventoryService.updateInventory(inventoryId, currentUser.userId(), dto)));
    }

    @DeleteMapping("/{inventoryId}")
    @PreAuthorize("hasRole('VOLUNTEER')")
    public ResponseEntity<ApiResponse<Void>> deleteInventory(
            @PathVariable String inventoryId,
            @AuthenticationPrincipal AuthenticatedUser currentUser) {
        inventoryService.deleteInventory(inventoryId, currentUser.userId());
        return ResponseEntity.ok(ApiResponse.ok("Item removed from inventory"));
    }
}

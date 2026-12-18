package com.blanketrun.location;

import com.blanketrun.common.GeoUtils;
import com.blanketrun.inventory.InventoryItem;
import com.blanketrun.inventory.InventoryRepository;
import com.blanketrun.inventory.dto.InventoryResponse;
import com.blanketrun.location.dto.NearbyMapResponse;
import com.blanketrun.request.RequestRepository;
import com.blanketrun.request.ResourceRequest;
import com.blanketrun.request.dto.RequestResponse;
import com.blanketrun.user.User;
import com.blanketrun.user.UserRepository;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class LocationService {

    private final UserRepository userRepository;
    private final RequestRepository requestRepository;
    private final InventoryRepository inventoryRepository;

    public LocationService(
            UserRepository userRepository,
            RequestRepository requestRepository,
            InventoryRepository inventoryRepository
    ) {
        this.userRepository = userRepository;
        this.requestRepository = requestRepository;
        this.inventoryRepository = inventoryRepository;
    }

    public NearbyMapResponse findNearby(
            String currentUserId,
            Double latParam,
            Double lngParam,
            double radiusKm,
            int page,
            int size
    ) {
        User me = userRepository.findById(currentUserId).orElse(null);
        double lat = latParam != null ? latParam : (me != null && me.getLatitude() != null ? me.getLatitude() : 45.5152);
        double lng = lngParam != null ? lngParam : (me != null && me.getLongitude() != null ? me.getLongitude() : -122.6784);

        List<String> cells = GeoUtils.neighborGeohashes4(lat, lng);

        // 1. Nearby Users via GSI_GEOHASH (zero scans)
        Map<String, User> uniqueUsers = new LinkedHashMap<>();
        for (String cell : cells) {
            for (User u : userRepository.findByGeohash4(cell)) {
                uniqueUsers.putIfAbsent(u.getUserId(), u);
            }
        }

        List<NearbyMapResponse.NearbyUserPin> allPins = uniqueUsers.values().stream()
                .filter(u -> GeoUtils.distanceKm(lat, lng, u.getLatitude(), u.getLongitude()) <= radiusKm)
                .sorted(Comparator.comparingDouble(u -> GeoUtils.distanceKm(lat, lng, u.getLatitude(), u.getLongitude())))
                .map(u -> new NearbyMapResponse.NearbyUserPin(
                        u.getUserId(),
                        u.getName(),
                        u.getInitials(),
                        u.getRole(),
                        u.getLocation(),
                        u.getLatitude(),
                        u.getLongitude(),
                        GeoUtils.formatMiles(lat, lng, u.getLatitude(), u.getLongitude()),
                        GeoUtils.distanceKm(lat, lng, u.getLatitude(), u.getLongitude())
                ))
                .toList();

        List<NearbyMapResponse.NearbyUserPin> volunteers = paginate(
                allPins.stream().filter(p -> "VOLUNTEER".equalsIgnoreCase(p.role())).toList(), page, size);
        List<NearbyMapResponse.NearbyUserPin> organizers = paginate(
                allPins.stream().filter(p -> "ORGANIZER".equalsIgnoreCase(p.role())).toList(), page, size);

        // 2. Nearby Pending Requests via GSI_GEOHASH (zero scans)
        Map<String, ResourceRequest> uniqueRequests = new LinkedHashMap<>();
        for (String cell : cells) {
            for (ResourceRequest r : requestRepository.findByGeohash4(cell)) {
                if ("PENDING".equals(r.getStatus()) && r.getAmount() != null && r.getAmount() > 0) {
                    uniqueRequests.putIfAbsent(r.getRequestId(), r);
                }
            }
        }
        List<RequestResponse> requests = paginate(
                uniqueRequests.values().stream()
                        .filter(r -> GeoUtils.distanceKm(lat, lng, r.getLatitude(), r.getLongitude()) <= radiusKm)
                        .sorted(Comparator.comparingDouble(r -> GeoUtils.distanceKm(lat, lng, r.getLatitude(), r.getLongitude())))
                        .map(r -> RequestResponse.from(r, lat, lng))
                        .toList(),
                page, size);

        // 3. Nearby Active Inventory via GSI_GEOHASH (zero scans)
        Map<String, InventoryItem> uniqueInventory = new LinkedHashMap<>();
        for (String cell : cells) {
            for (InventoryItem item : inventoryRepository.findByGeohash4(cell)) {
                if ("ACTIVE".equals(item.getStatus()) && item.getAmount() != null && item.getAmount() > 0) {
                    uniqueInventory.putIfAbsent(item.getInventoryId(), item);
                }
            }
        }
        List<InventoryResponse> inventory = paginate(
                uniqueInventory.values().stream()
                        .filter(i -> GeoUtils.distanceKm(lat, lng, i.getLatitude(), i.getLongitude()) <= radiusKm)
                        .sorted(Comparator.comparingDouble(i -> GeoUtils.distanceKm(lat, lng, i.getLatitude(), i.getLongitude())))
                        .map(i -> InventoryResponse.from(i, lat, lng))
                        .toList(),
                page, size);

        return new NearbyMapResponse(lat, lng, radiusKm, volunteers, organizers, requests, inventory);
    }

    private static <T> List<T> paginate(List<T> list, int page, int size) {
        if (page < 0 || size <= 0) {
            return List.of();
        }
        int from = Math.min(page * size, list.size());
        int to = Math.min(from + size, list.size());
        return list.subList(from, to);
    }
}

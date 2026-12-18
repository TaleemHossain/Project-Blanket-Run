package com.blanketrun.request;

import com.blanketrun.common.CodeSecurityUtil;
import com.blanketrun.common.ConflictException;
import com.blanketrun.common.ForbiddenException;
import com.blanketrun.common.GeohashUtil;
import com.blanketrun.common.ResourceNotFoundException;
import com.blanketrun.notification.NotificationService;
import com.blanketrun.request.dto.CreateRequestDto;
import com.blanketrun.request.dto.CreateRequestResponse;
import com.blanketrun.request.dto.RequestResponse;
import com.blanketrun.request.dto.UpdateRequestDto;
import com.blanketrun.storage.StorageService;
import com.blanketrun.user.User;
import com.blanketrun.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class RequestService {

    private final RequestRepository requestRepository;
    private final UserRepository userRepository;
    private final CodeSecurityUtil codeSecurityUtil;
    private final NotificationService notificationService;
    private final StorageService storageService;

    public RequestService(
            RequestRepository requestRepository,
            UserRepository userRepository,
            CodeSecurityUtil codeSecurityUtil,
            NotificationService notificationService,
            StorageService storageService
    ) {
        this.requestRepository = requestRepository;
        this.userRepository = userRepository;
        this.codeSecurityUtil = codeSecurityUtil;
        this.notificationService = notificationService;
        this.storageService = storageService;
    }

    public CreateRequestResponse createRequest(String organizerId, CreateRequestDto dto) {
        User organizer = userRepository.findById(organizerId)
                .orElseThrow(() -> new ResourceNotFoundException("Organizer not found"));

        storageService.validateAndVerifyOwnedKeys(organizerId, "requests", dto.imageUrls());

        String now = Instant.now().toString();
        String requestId = "req_" + UUID.randomUUID();
        double lat = dto.latitude() != null ? dto.latitude()
                : (organizer.getLatitude() != null ? organizer.getLatitude() : 45.5152);
        double lng = dto.longitude() != null ? dto.longitude()
                : (organizer.getLongitude() != null ? organizer.getLongitude() : -122.6784);

        String privateReferenceCode = codeSecurityUtil.generateSixDigitCode();

        ResourceRequest req = new ResourceRequest();
        req.setRequestId(requestId);
        req.setOrganizerId(organizerId);
        req.setOrg(organizer.getName());
        req.setInitials(organizer.getInitials());
        req.setColor(organizer.getColor() != null ? organizer.getColor() : "sage");
        req.setTitle(dto.title().trim());
        req.setNote(StringUtils.hasText(dto.note()) ? dto.note().trim() : "A new community request.");
        req.setOriginal(dto.original());
        req.setAmount(dto.original());
        req.setAddress(StringUtils.hasText(dto.address()) ? dto.address().trim() : organizer.getLocation());
        req.setLatitude(lat);
        req.setLongitude(lng);
        req.setGeohash4(GeohashUtil.encode(lat, lng, 4));
        req.setPhone(StringUtils.hasText(dto.phone()) ? dto.phone().trim() : organizer.getPhone());
        req.setContactEmail(StringUtils.hasText(dto.contactEmail()) ? dto.contactEmail().trim() : organizer.getEmail());
        req.setImageUrls(dto.imageUrls() != null ? List.copyOf(dto.imageUrls()) : List.of());
        req.setPrivateCodeHash(codeSecurityUtil.hashCode(privateReferenceCode));
        req.setStatus("PENDING");
        req.setCreatedAt(now);
        req.setUpdatedAt(now);

        requestRepository.save(req);

        RequestResponse publicResponse = RequestResponse.from(req, null, null);
        notificationService.broadcastNewRequest(publicResponse);

        return new CreateRequestResponse(publicResponse, privateReferenceCode);
    }

    public RequestResponse editRequest(String requestId, String organizerId, UpdateRequestDto dto) {
        ResourceRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Request not found"));

        if (!req.getOrganizerId().equals(organizerId)) {
            throw new ForbiddenException("You can only edit your own requests");
        }
        if ("CANCELLED".equals(req.getStatus()) || "COMPLETED".equals(req.getStatus())) {
            throw new ConflictException("Cannot edit a " + req.getStatus().toLowerCase() + " request");
        }

        req.setTitle(dto.title().trim());
        if (dto.note() != null) {
            req.setNote(dto.note().trim());
        }
        if (StringUtils.hasText(dto.address())) {
            req.setAddress(dto.address().trim());
        }
        if (dto.latitude() != null && dto.longitude() != null) {
            req.setLatitude(dto.latitude());
            req.setLongitude(dto.longitude());
            req.setGeohash4(GeohashUtil.encode(dto.latitude(), dto.longitude(), 4));
        }
        if (StringUtils.hasText(dto.phone())) {
            req.setPhone(dto.phone().trim());
        }
        if (StringUtils.hasText(dto.contactEmail())) {
            req.setContactEmail(dto.contactEmail().trim());
        }
        if (dto.imageUrls() != null) {
            storageService.validateAndVerifyOwnedKeys(organizerId, "requests", dto.imageUrls());
            req.setImageUrls(List.copyOf(dto.imageUrls()));
        }
        if (dto.original() != null) {
            int alreadyAllocated = req.getOriginal() - req.getAmount();
            if (dto.original() < alreadyAllocated) {
                throw new ConflictException("Quantity cannot be less than already allocated amount (" + alreadyAllocated + ")");
            }
            req.setOriginal(dto.original());
            req.setAmount(dto.original() - alreadyAllocated);
            req.setStatus(req.getAmount() == 0 ? "IN_PROGRESS" : "PENDING");
        }
        req.setUpdatedAt(Instant.now().toString());
        requestRepository.save(req);

        return RequestResponse.from(req, null, null);
    }

    public RequestResponse cancelRequest(String requestId, String organizerId) {
        ResourceRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Request not found"));

        if (!req.getOrganizerId().equals(organizerId)) {
            throw new ForbiddenException("You can only cancel your own requests");
        }
        if ("COMPLETED".equals(req.getStatus())) {
            throw new ConflictException("Cannot cancel a completed request");
        }

        req.setStatus("CANCELLED");
        req.setUpdatedAt(Instant.now().toString());
        requestRepository.save(req);
        return RequestResponse.from(req, null, null);
    }

    public List<RequestResponse> getMyRequests(String organizerId, String statusFilter) {
        return requestRepository.findByOrganizerId(organizerId).stream()
                .filter(r -> !StringUtils.hasText(statusFilter) || statusFilter.equalsIgnoreCase(r.getStatus()))
                .map(r -> RequestResponse.from(r, null, null))
                .toList();
    }

    public List<RequestResponse> getPendingRequests(String viewerId) {
        User viewer = userRepository.findById(viewerId).orElse(null);
        Double lat = viewer != null ? viewer.getLatitude() : null;
        Double lng = viewer != null ? viewer.getLongitude() : null;

        return requestRepository.findByStatus("PENDING").stream()
                .filter(r -> r.getAmount() != null && r.getAmount() > 0)
                .map(r -> RequestResponse.from(r, lat, lng))
                .toList();
    }

    public RequestResponse getRequestById(String requestId, String viewerId) {
        ResourceRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Request not found"));
        User viewer = userRepository.findById(viewerId).orElse(null);
        Double lat = viewer != null ? viewer.getLatitude() : null;
        Double lng = viewer != null ? viewer.getLongitude() : null;
        return RequestResponse.from(req, lat, lng);
    }
}

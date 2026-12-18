package com.blanketrun.notification;

import com.blanketrun.notification.dto.NotificationResponse;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final SimpMessagingTemplate messagingTemplate;

    public NotificationService(
            NotificationRepository notificationRepository,
            SimpMessagingTemplate messagingTemplate
    ) {
        this.notificationRepository = notificationRepository;
        this.messagingTemplate = messagingTemplate;
    }

    public NotificationResponse notifyUser(
            String userId,
            String type,
            String title,
            String message,
            String referenceId
    ) {
        Instant now = Instant.now();
        String notificationId = now.toEpochMilli() + "-" + UUID.randomUUID();

        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setNotificationId(notificationId);
        notification.setType(type);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setReferenceId(referenceId);
        notification.setRead(false);
        notification.setCreatedAt(now.toString());
        notification.setTtlEpoch(now.plusSeconds(30L * 86400L).getEpochSecond());

        notificationRepository.save(notification);

        NotificationResponse response = NotificationResponse.from(notification);
        messagingTemplate.convertAndSendToUser(userId, "/queue/notifications", response);
        return response;
    }

    public void broadcastNewRequest(Object requestPayload) {
        messagingTemplate.convertAndSend("/topic/requests", requestPayload);
    }

    public List<NotificationResponse> getMyNotifications(String userId) {
        return notificationRepository.findByUserId(userId).stream()
                .map(NotificationResponse::from)
                .toList();
    }

    public NotificationResponse markAsRead(String userId, String notificationId) {
        Notification target = notificationRepository.findByUserId(userId).stream()
                .filter(n -> n.getNotificationId().equals(notificationId))
                .findFirst()
                .orElseThrow(() -> new com.blanketrun.common.ResourceNotFoundException("Notification not found"));
        target.setRead(true);
        notificationRepository.save(target);
        return NotificationResponse.from(target);
    }
}

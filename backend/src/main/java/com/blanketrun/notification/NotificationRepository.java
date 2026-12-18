package com.blanketrun.notification;

import java.util.List;

public interface NotificationRepository {

    Notification save(Notification notification);

    List<Notification> findByUserId(String userId);
}

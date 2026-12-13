package ru.kpk.courses_service.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import ru.kpk.courses_service.model.Enrollment;
import ru.kpk.courses_service.model.LearningNotification;
import ru.kpk.courses_service.repository.LearningNotificationRepository;

@Service
public class LearningNotifications {
    private final LearningNotificationRepository notifications;

    public LearningNotifications(LearningNotificationRepository notifications) {
        this.notifications = notifications;
    }

    public void add(Enrollment enrollment, String message) {
        var item = new LearningNotification();
        item.enrollmentId = enrollment.getId();
        item.userId = enrollment.getUserId();
        item.message = message;
        item.createdAt = LocalDateTime.now();
        notifications.save(item);
    }

    public List<LearningNotification> list(UUID userId) {
        return notifications.findAllByUserIdOrderByCreatedAtDesc(userId);
    }
}

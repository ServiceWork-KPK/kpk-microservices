package ru.kpk.courses_service.patterns.observer;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import ru.kpk.courses_service.service.LearningNotifications;

@Component
public class CertificateObserver implements CourseObserver {
    private final LearningNotifications notifications;

    public CertificateObserver(LearningNotifications notifications) { this.notifications = notifications; }

    @Override @EventListener
    public void onCourseCompleted(CourseCompletedEvent event) {
        notifications.add(event.enrollment(), "Сертификат о прохождении курса доступен для скачивания");
    }
}

package ru.kpk.courses_service.service;

import java.time.LocalDate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.kpk.courses_service.model.EnrollmentStatus;
import ru.kpk.courses_service.repository.*;

@Service
public class FlowReminder {
    private final FlowRepository flows;
    private final EnrollmentRepository enrollments;
    private final LearningNotificationRepository items;
    private final LearningNotifications notifications;

    public FlowReminder(FlowRepository flows, EnrollmentRepository enrollments,
                        LearningNotificationRepository items, LearningNotifications notifications) {
        this.flows = flows;
        this.enrollments = enrollments;
        this.items = items;
        this.notifications = notifications;
    }

    @Scheduled(fixedDelay = 900_000)
    @Transactional
    public void notifyStart() {
        var today = LocalDate.now();
        for (var flow : flows.findAllByStartsOn(today)) {
            for (var enrollment : enrollments.findAllByFlowIdAndStatus(flow.id, EnrollmentStatus.ACTIVE)) {
                String message = "Сегодня начинается обучение по курсу «" + enrollment.getCourse().getTitle() + "»";
                enrollments.lock(enrollment.getId());
                if (enrollment.getStatus() == EnrollmentStatus.ACTIVE
                        && !items.existsByEnrollmentIdAndMessage(enrollment.getId(), message)) {
                    notifications.add(enrollment, message);
                }
            }
        }
    }
}

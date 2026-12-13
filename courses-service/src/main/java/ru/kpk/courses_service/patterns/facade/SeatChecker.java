package ru.kpk.courses_service.patterns.facade;

import java.util.UUID;
import org.springframework.stereotype.Component;
import ru.kpk.courses_service.model.EnrollmentStatus;
import ru.kpk.courses_service.repository.EnrollmentRepository;

@Component
public class SeatChecker {
    private final EnrollmentRepository enrollments;

    public SeatChecker(EnrollmentRepository enrollments) {
        this.enrollments = enrollments;
    }

    public boolean hasAvailableSeats(UUID courseId, UUID flowId, Integer capacity) {
        return capacity == null || enrollments.countByCourseIdAndFlowIdAndStatusNot(
                courseId, flowId, EnrollmentStatus.REJECTED) < capacity;
    }
}

package ru.kpk.courses_service.patterns.facade;

import java.util.UUID;
import org.springframework.stereotype.Component;
import ru.kpk.courses_service.config.ServiceAccess.Actor;
import ru.kpk.courses_service.model.Enrollment;
import ru.kpk.courses_service.model.EnrollmentStatus;
import ru.kpk.courses_service.service.EnrollmentService;

@Component
public class EnrollmentFacade {
    private final EnrollmentService enrollments;
    private final PaymentSystem payments;

    public EnrollmentFacade(EnrollmentService enrollments, PaymentSystem payments) {
        this.enrollments = enrollments;
        this.payments = payments;
    }

    public Result enroll(Actor actor, UUID courseId, UUID flowId) {
        var enrollment = enrollments.enroll(actor, courseId, flowId);
        PaymentSystem.Checkout checkout = null;
        if (enrollment.getStatus() == EnrollmentStatus.PENDING_PAYMENT) {
            checkout = payments.processPayment(enrollment);
        }
        return new Result(enrollment, checkout);
    }

    public record Result(Enrollment enrollment, PaymentSystem.Checkout payment) {}
}

package ru.kpk.courses_service.service;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.kpk.courses_service.config.ServiceAccess.Actor;
import ru.kpk.courses_service.model.*;
import ru.kpk.courses_service.patterns.facade.SeatChecker;
import ru.kpk.courses_service.patterns.state.*;
import ru.kpk.courses_service.repository.*;

@Service
public class EnrollmentService {
    private final EnrollmentRepository enrollments;
    private final CourseRepository courses;
    private final FlowRepository flows;
    private final SeatChecker seats;
    private final ApplicationEventPublisher events;
    private final LearningNotifications notifications;
    private final ru.kpk.courses_service.audit.AuditLog audit;

    public EnrollmentService(EnrollmentRepository enrollments, CourseRepository courses,
                             FlowRepository flows, SeatChecker seats, ApplicationEventPublisher events, LearningNotifications notifications,
                             ru.kpk.courses_service.audit.AuditLog audit) {
        this.enrollments = enrollments;
        this.courses = courses;
        this.flows = flows;
        this.seats = seats;
        this.events = events;
        this.notifications = notifications;
        this.audit = audit;
    }

    @Transactional
    public Enrollment enroll(Actor actor, UUID courseId, UUID flowId) {
        actor.require("USER");
        var course = courses.lock(courseId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        var existing = enrollments.findFirstByUserIdAndCourseIdAndFlowIdAndStatusNotOrderByCreatedAtDesc(
                actor.id(), courseId, flowId, EnrollmentStatus.REJECTED);
        if (existing.isPresent()) return existing.get();
        if (course.getStatus() != CourseStatus.PUBLISHED) throw conflict("Курс не опубликован");
        var courseFlows = flows.findAllByCourseIdOrderByStartsOn(courseId);
        Integer capacity = course.getCapacity();
        if (flowId != null) {
            var flow = courseFlows.stream().filter(f -> f.id.equals(flowId)).findFirst()
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Поток не найден"));
            if (flow.endsOn.isBefore(LocalDate.now())) throw conflict("Поток завершён");
            capacity = flow.capacity;
        } else if (!courseFlows.isEmpty()) {
            throw new IllegalArgumentException("Выберите поток");
        }
        if (!seats.hasAvailableSeats(courseId, flowId, capacity)) throw conflict("Свободных мест нет");

        var enrollment = new Enrollment();
        enrollment.setUserId(actor.id());
        enrollment.setStudentName(actor.displayName() == null ? actor.email() : actor.displayName());
        enrollment.setCourse(course);
        enrollment.setFlowId(flowId);
        enrollment.setAgreedPrice(course.getPrice());
        enrollment.setStatus(course.getPrice().signum() == 0 ? EnrollmentStatus.ACTIVE : EnrollmentStatus.PENDING_PAYMENT);
        enrollments.save(enrollment);
        audit.add(actor.id(), enrollment.getId().toString(), "ENROLLMENT_CREATED", enrollment.getStatus().name());
        if (enrollment.getStatus() == EnrollmentStatus.ACTIVE) notifications.add(enrollment, "Материалы курса открыты");
        return enrollment;
    }

    public Enrollment read(UUID id) {
        if (id == null) throw new IllegalArgumentException("Укажите идентификатор записи");
        return enrollments.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    public Enrollment locked(UUID id) {
        if (id == null) throw new IllegalArgumentException("Укажите идентификатор записи");
        return enrollments.lock(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    public List<Enrollment> getUserEnrollments(UUID userId) { return enrollments.findAllByUserId(userId); }

    @Transactional
    public void updatePayment(PaymentUpdate request) {
        var enrollment = locked(request.enrollmentId());
        if (request.paymentId() == null || !enrollment.getUserId().equals(request.userId())
                || !enrollment.getCourse().getId().equals(request.courseId())
                || (enrollment.getPaymentId() != null && !enrollment.getPaymentId().equals(request.paymentId()))
                || (enrollment.getAgreedPrice() != null && enrollment.getAgreedPrice().signum() == 0)) {
            throw conflict("Платёж не соответствует записи");
        }
        var context = new EnrollmentContext(events);
        switch (enrollment.getStatus()) {
            case PENDING_PAYMENT -> context.setCurrentState(new PendingPaymentState());
            case PENDING_REVIEW -> context.setCurrentState(new PendingReviewState());
            case ACTIVE -> context.setCurrentState(new ActiveState());
            case COMPLETED -> context.setCurrentState(new CompletedState());
            case REJECTED -> context.setCurrentState(new RejectedState());
        }
        var status = enrollment.getStatus();
        switch (request.status()) {
            case "PENDING_REVIEW" -> {
                if (status == EnrollmentStatus.PENDING_PAYMENT) context.pay();
                else if (status != EnrollmentStatus.PENDING_REVIEW && status != EnrollmentStatus.ACTIVE
                        && status != EnrollmentStatus.COMPLETED) throw conflict("Запись отклонена");
            }
            case "ACTIVE" -> {
                if (status == EnrollmentStatus.PENDING_REVIEW) context.approve();
                else if (status != EnrollmentStatus.ACTIVE && status != EnrollmentStatus.COMPLETED) {
                    throw conflict("Оплата ещё не подтверждена");
                }
            }
            case "REJECTED" -> {
                if (status == EnrollmentStatus.PENDING_PAYMENT || status == EnrollmentStatus.PENDING_REVIEW) context.reject();
                else if (status != EnrollmentStatus.REJECTED) throw conflict("Запись уже активирована");
            }
            case "REFUNDED" -> context.setCurrentState(new RejectedState());
            default -> throw new IllegalArgumentException("Неизвестный статус оплаты");
        }
        enrollment.setPaymentId(request.paymentId());
        enrollment.setStatus(EnrollmentStatus.valueOf(context.getStatus()));
        if (status != enrollment.getStatus()) {
            audit.add(request.actorId(), enrollment.getId().toString(), "ENROLLMENT_STATUS", enrollment.getStatus().name());
            switch (enrollment.getStatus()) {
                case PENDING_REVIEW -> notifications.add(enrollment, "Оплата получена. Покупка ожидает проверки");
                case ACTIVE -> notifications.add(enrollment, "Покупка одобрена. Материалы курса открыты");
                case REJECTED -> notifications.add(enrollment, "REFUNDED".equals(request.status())
                        ? "Возврат оформлен. Доступ к курсу закрыт" : "Запись на курс закрыта");
                default -> { }
            }
        }
        enrollments.save(enrollment);
    }

    private ResponseStatusException conflict(String reason) {
        return new ResponseStatusException(HttpStatus.CONFLICT, reason);
    }

    public record PaymentUpdate(UUID enrollmentId, UUID userId, UUID courseId, UUID paymentId, String status, UUID actorId) {}
}

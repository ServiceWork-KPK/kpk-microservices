package ru.kpk.courses_service.patterns.state;

import org.springframework.context.ApplicationEventPublisher;

public class EnrollmentContext {
    private final ru.kpk.courses_service.model.Enrollment enrollment;
    private EnrollmentState currentState; // Текущий статус
    private final ApplicationEventPublisher eventPublisher; // Для отправки событий

    // Новая запись по умолчанию ждёт оплату
    public EnrollmentContext(ApplicationEventPublisher eventPublisher) {
        this(eventPublisher, null);
    }

    public EnrollmentContext(ApplicationEventPublisher eventPublisher, ru.kpk.courses_service.model.Enrollment enrollment) {
        this.enrollment = enrollment;
        this.currentState = new PendingPaymentState();
        this.eventPublisher = eventPublisher;
    }

    // Сменить статус
    public void setCurrentState(EnrollmentState state) {
        this.currentState = state;
    }

    // Узнать текущий статус
    public String getStatus() {
        return currentState.getStatusName();
    }

    public void pay() { currentState.pay(this); }
    public void approve() { currentState.approve(this); }
    public void reject() { currentState.reject(this); }
    public ru.kpk.courses_service.model.Enrollment enrollment() { return enrollment; }

    public void complete() { currentState.complete(this, this.eventPublisher); }
}

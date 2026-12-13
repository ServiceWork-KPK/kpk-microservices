package ru.kpk.courses_service.patterns.state;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.context.ApplicationEventPublisher;
import ru.kpk.courses_service.patterns.observer.CourseCompletedEvent;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class EnrollmentContextTest {

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private EnrollmentContext context;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        context = new EnrollmentContext(eventPublisher);
    }

    // Успешная оплата, запись уходит на проверку
    @Test
    void pay_ShouldChangeStateToPendingReview() {
        context.pay();
        assertEquals("PENDING_REVIEW", context.getStatus(), "После оплаты статус должен стать PENDING_REVIEW");
    }

    // Попытка оплатить уже оплаченный курс
    @Test
    void pay_WhenAlreadyPendingReview_ShouldNotChangeState() {
        context.pay();
        assertEquals("PENDING_REVIEW", context.getStatus());
        context.pay();
        assertEquals("PENDING_REVIEW", context.getStatus(),
                "Повторная оплата не должна менять статус");
    }

    // Успешное завершение активного курса
    @Test
    void approveAndComplete_ShouldSendEventAndChangeState() {
        context.pay();
        context.approve();
        assertEquals("ACTIVE", context.getStatus());
        context.complete();
        assertEquals("COMPLETED", context.getStatus(),
                "После завершения статус должен стать COMPLETED");
        verify(eventPublisher, times(1)).publishEvent(any(CourseCompletedEvent.class));
    }

    // Нельзя завершить неактивный курс
    @Test
    void complete_WhenPendingReview_ShouldNotChangeState() {
        context.pay();
        assertEquals("PENDING_REVIEW", context.getStatus());
        context.complete();
        assertEquals("PENDING_REVIEW", context.getStatus(),
                "Нельзя завершить курс, который не активен");
        verify(eventPublisher, never()).publishEvent(any());
    }

    // Отклонение оплаченного курса
    @Test
    void reject_WhenPendingReview_ShouldChangeStateToRejected() {
        context.pay();
        context.reject();
        assertEquals("REJECTED", context.getStatus(),
                "Из PENDING_REVIEW можно отклонить заявку");
    }
}
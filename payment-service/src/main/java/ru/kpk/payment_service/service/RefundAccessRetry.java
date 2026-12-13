package ru.kpk.payment_service.service;

import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import ru.kpk.payment_service.repository.PaymentRepository;

@Component
public class RefundAccessRetry {
    private final PaymentRepository payments;
    private final PaymentService service;

    public RefundAccessRetry(PaymentRepository payments, PaymentService service) {
        this.payments = payments;
        this.service = service;
    }

    @Scheduled(fixedDelay = 30_000, initialDelay = 30_000)
    public void retry() {
        for (var id : payments.findRefundsAwaitingAccessClosure()) {
            try {
                service.retryRefundAccess(id);
            } catch (RuntimeException ex) {
                LoggerFactory.getLogger(getClass()).warn("Не удалось закрыть запись после возврата {}", id, ex);
            }
        }
    }
}

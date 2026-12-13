package ru.kpk.payment_service.report;

import java.io.IOException;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.kpk.payment_service.config.ServiceAccess;
import ru.kpk.payment_service.model.Payment;
import ru.kpk.payment_service.repository.RefundRepository;
import ru.kpk.payment_service.service.PaymentService;

@RestController
public class PaymentReports {
    private final PaymentService payments;
    private final RefundRepository refunds;
    private final ServiceAccess access;

    public PaymentReports(PaymentService payments, RefundRepository refunds, ServiceAccess access) {
        this.payments = payments;
        this.refunds = refunds;
        this.access = access;
    }

    @GetMapping("/admin/reports/payments")
    public ResponseEntity<byte[]> report(@RequestHeader(value = "Authorization", required = false) String token,
                                         @RequestParam(required = false) Payment.Status status,
                                         @RequestParam(required = false) UUID courseId,
                                         @RequestParam(required = false) Instant from,
                                         @RequestParam(required = false) Instant to) throws IOException {
        var report = new ExcelReport("payments", "Платёж", "Курс", "Слушатель", "Сумма, RUB", "Статус", "Создан",
                "Оплачен", "Сумма возврата", "Дата возврата");
        for (var item : payments.list(access.authenticate(token), status, courseId, from, to)) {
            var refund = refunds.findByTransactionId(item.id).orElse(null);
            report.add(item.id, item.courseId, item.userId, item.amount, item.status, item.createdAt,
                    item.paidAt, refund == null ? null : refund.amount, refund == null ? null : refund.createdAt);
        }
        return report.response();
    }
}

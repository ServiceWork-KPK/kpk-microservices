package ru.kpk.payment_service.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import ru.kpk.payment_service.config.ServiceAccess;
import ru.kpk.payment_service.config.ServiceAccess.Actor;
import ru.kpk.payment_service.model.*;
import ru.kpk.payment_service.model.Payment.RefundRequestStatus;
import ru.kpk.payment_service.model.Payment.Status;
import ru.kpk.payment_service.patterns.adapter.PaymentProcessor;
import ru.kpk.payment_service.repository.*;

@Service
public class PaymentService {
    private static final org.slf4j.Logger INTEGRATION = org.slf4j.LoggerFactory.getLogger("integration.payment");
    private final PaymentRepository payments;
    private final RefundRepository refunds;
    private final InvoiceRepository invoices;
    private final PaymentProcessor provider;
    private final RestClient courses;
    private final String secret;
    private final ru.kpk.payment_service.audit.AuditLog audit;

    public PaymentService(PaymentRepository payments, RefundRepository refunds, InvoiceRepository invoices,
                          PaymentProcessor provider, @Value("${app.courses-service.url}") String coursesUrl,
                          @Value("${app.internal-secret}") String secret, ru.kpk.payment_service.audit.AuditLog audit) {
        this.payments = payments;
        this.refunds = refunds;
        this.invoices = invoices;
        this.provider = provider;
        this.courses = ServiceAccess.client(coursesUrl);
        this.secret = secret;
        this.audit = audit;
    }

    @Transactional
    public Payment create(Order order) {
        if (order.enrollmentId() == null || order.userId() == null || order.courseId() == null
                || order.amount() == null || order.amount().signum() <= 0
                || order.amount().scale() > 2 || order.amount().precision() - order.amount().scale() > 10) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Некорректный заказ");
        }
        var existing = payments.findByEnrollmentId(order.enrollmentId());
        if (existing.isPresent()) {
            var payment = existing.get();
            if (!payment.userId.equals(order.userId()) || !payment.courseId.equals(order.courseId())
                    || payment.amount.compareTo(order.amount()) != 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Заказ уже существует с другими параметрами");
            }
            return payment;
        }
        var payment = new Payment();
        payment.id = order.enrollmentId();
        payment.enrollmentId = order.enrollmentId();
        payment.userId = order.userId();
        payment.courseId = order.courseId();
        payment.amount = order.amount();
        payment.status = Status.PENDING;
        payment.providerStatus = Payment.ProviderStatus.PENDING;
        payment.reviewStatus = Payment.ReviewStatus.PENDING;
        payment.createdAt = Instant.now();
        PaymentProcessor.Checkout checkout;
        try {
            checkout = provider.create(payment.id, payment.amount);
            INTEGRATION.info("Создан checkout для платежа {}", payment.id);
        } catch (RestClientException ex) {
            INTEGRATION.warn("Ошибка создания checkout, тип {}", ex.getClass().getSimpleName());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Провайдер не создал платёж");
        }
        payment.providerRef = checkout.reference();
        payment.paymentUrl = checkout.url();
        audit.add(order.userId(), payment.id.toString(), "PAYMENT_CREATED", payment.status.name());
        return payments.saveAndFlush(payment);
    }

    @Transactional
    public Payment providerCallback(UUID id, String signature) {
        if (provider.sandbox() || !provider.authentic(id, signature)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        var payment = locked(id);
        if (payment.status != Status.PENDING) return payment;
        PaymentProcessor.ProviderStatus result;
        try {
            result = provider.status(payment.providerRef);
            INTEGRATION.info("Статус платежа {} сверён с провайдером", id);
        } catch (RestClientException ex) {
            INTEGRATION.warn("Ошибка сверки статуса, тип {}", ex.getClass().getSimpleName());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Провайдер не подтвердил статус платежа");
        }
        if (result == null || result.amount() == null || result.amount().compareTo(payment.amount) != 0
                || !"RUB".equals(result.currency())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Сумма или валюта не совпадает с заказом");
        }
        if ("PAID".equals(result.state())) settle(payment);
        if ("FAILED".equals(result.state()) || "CANCELLED".equals(result.state())) {
            updateEnrollment(payment, "REJECTED", null);
            payment.status = Status.FAILED;
            payment.providerStatus = Payment.ProviderStatus.FAILED;
            audit.add(null, id.toString(), "PAYMENT_STATUS", payment.status.name());
        }
        return payment;
    }

    @Transactional
    public Payment sandbox(UUID id, Actor actor) {
        if (!provider.sandbox()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        var payment = locked(id);
        if (!payment.userId.equals(actor.id())) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        if (payment.status == Status.PENDING) settle(payment);
        return payment;
    }

    private void settle(Payment payment) {
        updateEnrollment(payment, "PENDING_REVIEW", null);
        payment.paidAt = Instant.now();
        payment.status = Status.PENDING_REVIEW;
        payment.providerStatus = Payment.ProviderStatus.PAID;
        audit.add(null, payment.id.toString(), "PAYMENT_STATUS", payment.status.name());
        var invoice = new Invoice();
        invoice.transactionId = payment.id;
        invoice.number = UUID.randomUUID();
        invoice.documentRef = "/payments/" + payment.id + "/invoice/document";
        invoice.amount = payment.amount;
        invoice.currency = "RUB";
        invoice.issuedAt = payment.paidAt;
        invoices.save(invoice);
    }

    @Transactional
    public Payment review(UUID id, Actor actor, boolean approved, String comment) {
        actor.require("ADMIN");
        var payment = locked(id);
        var target = approved ? Status.APPROVED : Status.REJECTED;
        if (payment.status == target) return payment;
        if (payment.status != Status.PENDING_REVIEW) throw invalidState();
        if (comment == null || comment.length() > 250 || (!approved && comment.isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Укажите комментарий до 250 символов");
        }
        updateEnrollment(payment, approved ? "ACTIVE" : "REJECTED", actor.id());
        payment.status = target;
        payment.reviewStatus = approved ? Payment.ReviewStatus.APPROVED : Payment.ReviewStatus.REJECTED;
        payment.reviewComment = comment;
        payment.reviewedBy = actor.id();
        audit.add(actor.id(), id.toString(), "PAYMENT_REVIEW", target.name());
        return payment;
    }

    @Transactional
    public RefundRequestView requestRefund(UUID id, Actor actor, String reason) {
        var payment = locked(id);
        if (!payment.userId.equals(actor.id())) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        if (!canRequestRefund(payment)) throw invalidState();
        if (reason == null || reason.isBlank() || reason.length() > 1000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Укажите причину возврата до 1000 символов");
        }
        payment.refundReason = reason.strip();
        payment.refundRequestedAt = Instant.now();
        payment.refundRequestStatus = RefundRequestStatus.REQUESTED;
        audit.add(actor.id(), id.toString(), "REFUND_REQUEST", "REQUESTED");
        return refundRequestView(payment);
    }

    @Transactional
    public RefundRequestView declineRefund(UUID id, Actor actor, String comment) {
        actor.require("ADMIN");
        var payment = locked(id);
        if (payment.refundRequestStatus != RefundRequestStatus.REQUESTED) throw invalidState();
        if (comment == null || comment.isBlank() || comment.length() > 1000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Укажите причину отказа до 1000 символов");
        }
        payment.refundDecisionComment = comment.strip();
        payment.refundRequestStatus = RefundRequestStatus.DECLINED;
        audit.add(actor.id(), id.toString(), "REFUND_REQUEST", "DECLINED");
        return refundRequestView(payment);
    }

    public List<RefundRequestView> myRefunds(Actor actor) {
        return payments.findAllByUserIdAndPaidAtIsNotNull(actor.id()).stream()
                .map(this::refundRequestView).toList();
    }

    public List<Payment> refundRequests(Actor actor) {
        actor.require("ADMIN");
        return payments.findAllByRefundRequestStatusIsNotNullOrderByRefundRequestedAtDesc();
    }

    private boolean canRequestRefund(Payment payment) {
        return payment.status == Status.APPROVED && payment.paidAt != null && payment.refundRequestStatus == null;
    }

    private RefundRequestView refundRequestView(Payment payment) {
        return new RefundRequestView(payment.id, payment.status, payment.refundRequestStatus,
                payment.refundReason, payment.refundDecisionComment, canRequestRefund(payment),
                Boolean.TRUE.equals(payment.refundAccessPending));
    }

    @Transactional
    public Refund refund(UUID id, Actor actor) {
        actor.require("ADMIN");
        var payment = locked(id);
        if (payment.status == Status.REFUNDED) {
            if (Boolean.TRUE.equals(payment.refundAccessPending)) closeRefundedEnrollment(payment, actor.id());
            return refunds.findByTransactionId(id).orElseThrow();
        }
        if (payment.paidAt == null || (payment.status != Status.REJECTED && payment.status != Status.APPROVED
                && payment.status != Status.PENDING_REVIEW)) throw invalidState();
        var refund = new Refund();
        refund.id = UUID.randomUUID();
        refund.transactionId = id;
        refund.status = "CONFIRMED";
        refund.reviewedBy = actor.id();
        refund.amount = payment.amount;
        try {
            refund.providerRef = provider.refund(payment.providerRef, id, payment.amount);
            INTEGRATION.info("Возврат платежа {} подтверждён", id);
        } catch (RestClientException ex) {
            INTEGRATION.warn("Ошибка возврата, тип {}", ex.getClass().getSimpleName());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Провайдер не подтвердил возврат");
        }
        refund.createdAt = Instant.now();
        payment.status = Status.REFUNDED;
        payment.providerStatus = Payment.ProviderStatus.REFUNDED;
        if (payment.refundRequestStatus == RefundRequestStatus.REQUESTED) {
            payment.refundRequestStatus = RefundRequestStatus.FULFILLED;
            audit.add(actor.id(), id.toString(), "REFUND_REQUEST", "FULFILLED");
        }
        audit.add(actor.id(), id.toString(), "PAYMENT_STATUS", payment.status.name());
        closeRefundedEnrollment(payment, actor.id());
        return refunds.save(refund);
    }

    @Transactional
    public void retryRefundAccess(UUID id) {
        var payment = locked(id);
        if (Boolean.TRUE.equals(payment.refundAccessPending)) {
            closeRefundedEnrollment(payment, refunds.findByTransactionId(id).orElseThrow().reviewedBy);
        }
    }

    private void closeRefundedEnrollment(Payment payment, UUID actorId) {
        try {
            updateEnrollment(payment, "REFUNDED", actorId);
            payment.refundAccessPending = false;
        } catch (ResponseStatusException ex) {
            // Сохраняем подтверждённый возврат и повторяем только закрытие доступа.
            payment.refundAccessPending = true;
        }
    }

    public Payment read(UUID id, Actor actor) {
        var payment = payments.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!payment.userId.equals(actor.id())) actor.require("ADMIN");
        return payment;
    }

    public Invoice invoice(UUID id, Actor actor) {
        read(id, actor);
        return invoices.findByTransactionId(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    public List<Payment> list(Actor actor, Status status, UUID courseId, Instant from, Instant to) {
        actor.require("ADMIN");
        return payments.findAll().stream()
                .filter(p -> (status == null || p.status == status) && (courseId == null || courseId.equals(p.courseId)))
                .filter(p -> (from == null || !p.createdAt.isBefore(from)) && (to == null || !p.createdAt.isAfter(to)))
                .sorted(Comparator.comparing((Payment p) -> p.createdAt).reversed()).toList();
    }

    private Payment locked(UUID id) {
        return payments.lock(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private void updateEnrollment(Payment payment, String status, UUID actorId) {
        try {
            courses.post().uri("/courses/enrollment/confirm-payment").header("X-Internal-Secret", secret)
                    .body(new EnrollmentUpdate(payment.enrollmentId, payment.id, payment.userId, payment.courseId,
                            status, actorId))
                    .retrieve().toBodilessEntity();
        } catch (RestClientException ex) {
            INTEGRATION.warn("Не удалось обновить состояние записи, тип {}", ex.getClass().getSimpleName());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Courses Service не подтвердил изменение записи");
        }
    }

    private ResponseStatusException invalidState() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Операция недоступна для текущего статуса оплаты");
    }

    private record EnrollmentUpdate(UUID enrollmentId, UUID paymentId, UUID userId, UUID courseId, String status, UUID actorId) {}

    public record RefundRequestView(UUID paymentId, Status paymentStatus, RefundRequestStatus refundRequestStatus,
                                    String refundReason, String refundDecisionComment, boolean canRequest,
                                    boolean refundAccessPending) {}

    public record Order(UUID enrollmentId, UUID userId, UUID courseId, BigDecimal amount) {}
}

package ru.kpk.payment_service.controller;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.kpk.payment_service.config.ServiceAccess;
import ru.kpk.payment_service.model.*;
import ru.kpk.payment_service.service.PaymentService;
import ru.kpk.payment_service.service.PaymentService.Order;
import ru.kpk.payment_service.service.PaymentService.RefundRequestView;
import ru.kpk.payment_service.service.InvoicePdf;

@RestController
public class PaymentController {
    private final PaymentService payments;
    private final ServiceAccess access;
    private final InvoicePdf invoicePdf;

    public PaymentController(PaymentService payments, ServiceAccess access, InvoicePdf invoicePdf) {
        this.payments = payments;
        this.access = access;
        this.invoicePdf = invoicePdf;
    }

    @PostMapping("/payments/create")
    public Payment create(@RequestHeader(value = "X-Internal-Secret", required = false) String secret,
                          @RequestBody Order order) {
        access.internal(secret);
        return payments.create(order);
    }

    @PostMapping("/payments/provider/callback")
    public Payment callback(@RequestHeader(value = "X-Provider-Signature", required = false) String signature,
                            @RequestBody Callback request) {
        return payments.providerCallback(request.id(), signature);
    }

    @PostMapping("/payments/{id}/sandbox")
    public Payment sandbox(@RequestHeader(value = "Authorization", required = false) String authorization, @PathVariable UUID id) {
        return payments.sandbox(id, access.authenticate(authorization));
    }

    @GetMapping("/payments/{id}")
    public Payment read(@RequestHeader(value = "Authorization", required = false) String authorization, @PathVariable UUID id) {
        return payments.read(id, access.authenticate(authorization));
    }

    @GetMapping("/payments/{id}/invoice")
    public Invoice invoice(@RequestHeader(value = "Authorization", required = false) String authorization, @PathVariable UUID id) {
        return payments.invoice(id, access.authenticate(authorization));
    }

    @GetMapping("/payments/my/refunds")
    public List<RefundRequestView> myRefunds(@RequestHeader(value = "Authorization", required = false) String authorization) {
        return payments.myRefunds(access.authenticate(authorization));
    }

    @PostMapping("/payments/{id}/refund-request")
    public RefundRequestView requestRefund(@RequestHeader(value = "Authorization", required = false) String authorization,
                                           @PathVariable UUID id, @RequestBody RefundRequest request) {
        return payments.requestRefund(id, access.authenticate(authorization), request.reason());
    }

    @GetMapping("/payments/{id}/invoice/document")
    public ResponseEntity<byte[]> receipt(
            @RequestHeader(value = "Authorization", required = false) String authorization, @PathVariable UUID id)
            throws IOException {
        var invoice = payments.invoice(id, access.authenticate(authorization));
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=receipt-" + invoice.number + ".pdf")
                .body(invoicePdf.render(invoice));
    }

    @PostMapping("/admin/payments/{id}/review")
    public Payment review(@RequestHeader(value = "Authorization", required = false) String authorization, @PathVariable UUID id,
                          @RequestBody Review request) {
        return payments.review(id, access.authenticate(authorization), request.approved(), request.comment());
    }

    @PostMapping("/admin/payments/{id}/refund")
    public Refund refund(@RequestHeader(value = "Authorization", required = false) String authorization, @PathVariable UUID id) {
        return payments.refund(id, access.authenticate(authorization));
    }

    @GetMapping("/admin/payments/refund-requests")
    public List<Payment> refundRequests(@RequestHeader(value = "Authorization", required = false) String authorization) {
        return payments.refundRequests(access.authenticate(authorization));
    }

    @PostMapping("/admin/payments/{id}/refund-request/decline")
    public RefundRequestView declineRefund(@RequestHeader(value = "Authorization", required = false) String authorization,
                                           @PathVariable UUID id, @RequestBody RefundDecline request) {
        return payments.declineRefund(id, access.authenticate(authorization), request.comment());
    }

    @GetMapping("/admin/payments")
    public List<Payment> list(@RequestHeader(value = "Authorization", required = false) String authorization,
                              @RequestParam(required = false) Payment.Status status,
                              @RequestParam(required = false) UUID courseId,
                              @RequestParam(required = false) Instant from,
                              @RequestParam(required = false) Instant to) {
        return payments.list(access.authenticate(authorization), status, courseId, from, to);
    }

    public record Callback(UUID id) {}
    public record Review(boolean approved, String comment) {}
    public record RefundRequest(String reason) {}
    public record RefundDecline(String comment) {}
}

package ru.kpk.payment_service.repository;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import ru.kpk.payment_service.model.Payment;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {
    Optional<Payment> findByEnrollmentId(UUID enrollmentId);
    List<Payment> findAllByUserIdAndPaidAtIsNotNull(UUID userId);
    List<Payment> findAllByRefundRequestStatusIsNotNullOrderByRefundRequestedAtDesc();

    @Query("select p.id from Payment p where p.refundAccessPending = true")
    List<UUID> findRefundsAwaitingAccessClosure();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.id = :id")
    Optional<Payment> lock(UUID id);
}

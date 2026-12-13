package ru.kpk.payment_service.repository;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.kpk.payment_service.model.Refund;

public interface RefundRepository extends JpaRepository<Refund, UUID> {
    java.util.Optional<Refund> findByTransactionId(UUID id);
}

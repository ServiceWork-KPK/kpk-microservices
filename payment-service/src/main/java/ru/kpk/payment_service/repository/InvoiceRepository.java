package ru.kpk.payment_service.repository;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.kpk.payment_service.model.Invoice;

public interface InvoiceRepository extends JpaRepository<Invoice, UUID> {
    java.util.Optional<Invoice> findByTransactionId(UUID id);
}

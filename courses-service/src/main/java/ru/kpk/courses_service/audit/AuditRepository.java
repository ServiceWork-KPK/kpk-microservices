package ru.kpk.courses_service.audit;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditRepository extends JpaRepository<AuditEntry, UUID> {
    long deleteByOccurredAtBefore(Instant limit);
}

package ru.kpk.payment_service.audit;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.data.domain.*;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@EnableScheduling
public class AuditLog {
    private final AuditRepository entries;

    public AuditLog(AuditRepository entries) { this.entries = entries; }

    public void add(UUID actor, String subject, String action, String outcome) {
        var entry = new AuditEntry();
        entry.actorId = actor;
        entry.subject = subject;
        entry.action = action;
        entry.outcome = outcome;
        entry.occurredAt = Instant.now();
        entries.save(entry);
        org.slf4j.LoggerFactory.getLogger(getClass()).info("{} {} {}", action, subject, outcome);
    }

    public Page<AuditEntry> list(int page) {
        return entries.findAll(PageRequest.of(Math.max(0, page), 100, Sort.by("occurredAt").descending()));
    }

    @Scheduled(cron = "0 25 2 * * *")
    @Transactional
    public void expire() { entries.deleteByOccurredAtBefore(Instant.now().minus(365, ChronoUnit.DAYS)); }
}

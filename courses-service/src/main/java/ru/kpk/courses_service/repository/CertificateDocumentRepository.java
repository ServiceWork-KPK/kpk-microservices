package ru.kpk.courses_service.repository;

import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.kpk.courses_service.model.CertificateDocument;

public interface CertificateDocumentRepository extends JpaRepository<CertificateDocument, UUID> {
    Optional<CertificateDocument> findByEnrollmentId(UUID enrollmentId);
    List<CertificateDocument> findAllByUserIdOrderByIssuedAtDesc(UUID userId);
}

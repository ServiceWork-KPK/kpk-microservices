package ru.kpk.courses_service.service;

import java.io.IOException;
import java.nio.file.*;
import java.util.Locale;
import java.util.UUID;
import org.apache.pdfbox.Loader;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import ru.kpk.courses_service.model.CertificateDocument;
import ru.kpk.courses_service.model.Enrollment;
import ru.kpk.courses_service.patterns.builder.Certificate;
import ru.kpk.courses_service.repository.CertificateDocumentRepository;
import ru.kpk.courses_service.repository.EnrollmentRepository;

@Service
public class CertificateFiles {
    private final CertificateDocumentRepository certificates;
    private final EnrollmentRepository enrollments;
    private final Path directory;
    private final Path fontPath;

    public CertificateFiles(CertificateDocumentRepository certificates, EnrollmentRepository enrollments,
                            @Value("${CERTIFICATES_DIR:./certificates}") String directory,
                            @Value("${CERTIFICATE_FONT:}") String fontPath) {
        this.certificates = certificates;
        this.enrollments = enrollments;
        this.directory = Path.of(directory).toAbsolutePath().normalize();
        this.fontPath = fontPath.isBlank() ? null : Path.of(fontPath);
    }

    public CertificateDocument issue(Enrollment enrollment) {
        var document = new CertificateDocument();
        document.enrollmentId = enrollment.getId();
        document.userId = enrollment.getUserId();
        document.number = "KPK-" + UUID.randomUUID().toString().toUpperCase(Locale.ROOT);
        document.fileKey = document.number + ".pdf";
        document.courseTitle = enrollment.getCourse().getTitle();
        document.issuedAt = enrollment.getCompletedAt();
        var path = resolve(document.fileKey);
        try {
            Files.createDirectories(directory);
            CertificatePdf.write(certificate(document, enrollment), path, fontPath);
        } catch (IOException | RuntimeException ex) {
            remove(path);
            throw new IllegalStateException("Не удалось сформировать сертификат", ex);
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) remove(path);
            }
        });
        return certificates.save(document);
    }

    public Path forDownload(CertificateDocument document) {
        var path = resolve(document.fileKey);
        if (!Files.isRegularFile(path)) return path;
        try {
            try (var pdf = Loader.loadPDF(path.toFile())) {
                if (pdf.getDocumentInformation().getCustomMetadataValue(CertificatePdf.TEMPLATE_KEY) != null) {
                    return path;
                }
            }
            var enrollment = enrollments.findById(document.enrollmentId);
            if (enrollment.isPresent()) {
                var updated = Files.createTempFile(directory, "certificate-", ".pdf");
                try {
                    CertificatePdf.write(certificate(document, enrollment.get()), updated, fontPath);
                    Files.move(updated, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } finally {
                    remove(updated);
                }
            }
        } catch (IOException | RuntimeException ex) {
            org.slf4j.LoggerFactory.getLogger(getClass()).warn("Не удалось обновить оформление сертификата {}", document.number, ex);
        }
        return path;
    }

    private Path resolve(String key) {
        var path = directory.resolve(key).normalize();
        if (!directory.equals(path.getParent())) throw new IllegalArgumentException("Некорректный ключ файла");
        return path;
    }

    private Certificate certificate(CertificateDocument document, Enrollment enrollment) {
        String name = enrollment.getStudentName() == null ? enrollment.getUserId().toString() : enrollment.getStudentName();
        return new Certificate.Builder().setStudentName(name).setCourseTitle(document.courseTitle)
                .setCertificateNumber(document.number).setIssueDate(document.issuedAt).build();
    }

    private void remove(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ex) {
            org.slf4j.LoggerFactory.getLogger(getClass()).warn("Не удалось удалить временный сертификат", ex);
        }
    }
}

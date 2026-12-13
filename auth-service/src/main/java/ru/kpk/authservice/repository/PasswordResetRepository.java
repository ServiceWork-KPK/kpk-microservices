package ru.kpk.authservice.repository;

import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import ru.kpk.authservice.model.PasswordReset;

public interface PasswordResetRepository extends JpaRepository<PasswordReset, String> {
    Optional<PasswordReset> findFirstByUserIdOrderByCreatedAtDesc(UUID userId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from PasswordReset r where r.hash = :hash")
    Optional<PasswordReset> lock(String hash);
    void deleteByUserId(UUID userId);
}

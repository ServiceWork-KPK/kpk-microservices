package ru.kpk.courses_service.audit;

import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;

@RestController
public class AuditController {
    private final AuditLog audit;
    private final ru.kpk.courses_service.config.ServiceAccess access;
    public AuditController(AuditLog audit , ru.kpk.courses_service.config.ServiceAccess access) { this.audit = audit; this.access = access; }

    @GetMapping("/admin/audit")
    
    public Page<AuditEntry> list(@RequestHeader(value = "Authorization", required = false) String token, @RequestParam(defaultValue = "0") int page) {
        access.authenticate(token).require("ADMIN");
        return audit.list(page);
    }
}

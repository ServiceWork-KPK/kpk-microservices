package ru.kpk.authservice.audit;

import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;

@RestController
public class AuditController {
    private final AuditLog audit;
    
    public AuditController(AuditLog audit ) { this.audit = audit;  }

    @GetMapping("/admin/audit")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    public Page<AuditEntry> list(@RequestParam(defaultValue = "0") int page) {
        
        return audit.list(page);
    }
}

package ru.kpk.courses_service.controller;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import ru.kpk.courses_service.config.ServiceAccess;
import ru.kpk.courses_service.model.Enrollment;
import ru.kpk.courses_service.patterns.facade.EnrollmentFacade;
import ru.kpk.courses_service.service.EnrollmentService;
import ru.kpk.courses_service.service.EnrollmentService.PaymentUpdate;

@RestController
public class EnrollmentController {
    private final EnrollmentFacade facade;
    private final EnrollmentService enrollments;
    private final ServiceAccess access;

    public EnrollmentController(EnrollmentFacade facade, EnrollmentService enrollments, ServiceAccess access) {
        this.facade = facade;
        this.enrollments = enrollments;
        this.access = access;
    }

    @PostMapping("/courses/{id}/enroll")
    public EnrollmentFacade.Result enroll(@RequestHeader(value = "Authorization", required = false) String authorization,
                                          @PathVariable UUID id, @RequestParam(required = false) UUID flowId) {
        return facade.enroll(access.authenticate(authorization), id, flowId);
    }

    @PostMapping("/enrollments")
    public EnrollmentFacade.Result enrollLegacy(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                @RequestParam UUID courseId, @RequestParam(required = false) UUID flowId) {
        return enroll(authorization, courseId, flowId);
    }

    @GetMapping({"/enrollments/my", "/me/enrollments"})
    public List<Enrollment> my(@RequestHeader(value = "Authorization", required = false) String authorization) {
        return enrollments.getUserEnrollments(access.authenticate(authorization).id());
    }

    @PostMapping("/courses/enrollment/confirm-payment")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirm(@RequestHeader(value = "X-Internal-Secret", required = false) String secret,
                        @RequestBody PaymentUpdate request) {
        access.internal(secret);
        enrollments.updatePayment(request);
    }
}

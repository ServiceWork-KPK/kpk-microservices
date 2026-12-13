package ru.kpk.courses_service.patterns.facade;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.kpk.courses_service.model.EnrollmentStatus;
import ru.kpk.courses_service.repository.EnrollmentRepository;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SeatCheckerTest {

    @Mock
    private EnrollmentRepository enrollments;

    @InjectMocks
    private SeatChecker seatChecker;

    @Test
    void hasAvailableSeats_whenCapacityIsUnlimited() {
        assertTrue(seatChecker.hasAvailableSeats(UUID.randomUUID(), null, null));
        verifyNoInteractions(enrollments);
    }

    @Test
    void hasAvailableSeats_whenFlowHasOneSeatLeft() {
        UUID courseId = UUID.randomUUID();
        UUID flowId = UUID.randomUUID();
        when(enrollments.countByCourseIdAndFlowIdAndStatusNot(courseId, flowId, EnrollmentStatus.REJECTED))
                .thenReturn(9L);

        assertTrue(seatChecker.hasAvailableSeats(courseId, flowId, 10));
    }

    @Test
    void hasNoAvailableSeats_whenFlowIsFull() {
        UUID courseId = UUID.randomUUID();
        UUID flowId = UUID.randomUUID();
        when(enrollments.countByCourseIdAndFlowIdAndStatusNot(courseId, flowId, EnrollmentStatus.REJECTED))
                .thenReturn(10L);

        assertFalse(seatChecker.hasAvailableSeats(courseId, flowId, 10));
    }
}

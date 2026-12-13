package ru.kpk.courses_service.patterns.observer;

import ru.kpk.courses_service.model.Enrollment;

public record CourseCompletedEvent(Enrollment enrollment) {}

package ru.kpk.courses_service.patterns.builder;

import java.time.LocalDateTime;

public class Certificate {
    private final String studentName;
    private final String courseTitle;
    private final String certificateNumber;
    private final LocalDateTime issueDate;

    private Certificate(Builder builder) {
        this.studentName = builder.studentName;
        this.courseTitle = builder.courseTitle;
        this.certificateNumber = builder.certificateNumber;
        this.issueDate = builder.issueDate;
    }

    public String getStudentName() { return studentName; }
    public String getCourseTitle() { return courseTitle; }
    public String getCertificateNumber() { return certificateNumber; }
    public LocalDateTime getIssueDate() { return issueDate; }

    public static class Builder {
        private String studentName;
        private String courseTitle;
        private String certificateNumber;
        private LocalDateTime issueDate;

        public Builder setStudentName(String studentName) {
            this.studentName = studentName;
            return this;
        }

        public Builder setCourseTitle(String courseTitle) {
            this.courseTitle = courseTitle;
            return this;
        }

        public Builder setCertificateNumber(String certificateNumber) {
            this.certificateNumber = certificateNumber;
            return this;
        }

        public Builder setIssueDate(LocalDateTime issueDate) {
            this.issueDate = issueDate;
            return this;
        }

        // Главный метод, который собирает объект
        public Certificate build() {
            java.util.Objects.requireNonNull(studentName, "studentName");
            java.util.Objects.requireNonNull(courseTitle, "courseTitle");
            java.util.Objects.requireNonNull(certificateNumber, "certificateNumber");
            java.util.Objects.requireNonNull(issueDate, "issueDate");
            return new Certificate(this);
        }
    }
}

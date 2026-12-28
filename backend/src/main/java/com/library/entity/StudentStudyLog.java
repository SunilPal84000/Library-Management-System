package com.library.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "student_study_logs", indexes = {
        @Index(name = "idx_study_logs_student_date", columnList = "student_id, study_date"),
        @Index(name = "idx_study_logs_date", columnList = "study_date")
})
public class StudentStudyLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @Column(name = "study_date", nullable = false)
    private LocalDate studyDate;

    @Column(name = "subject_name", nullable = false, length = 120)
    private String subjectName;

    @Column(name = "study_hours", nullable = false, precision = 5, scale = 2)
    private BigDecimal studyHours = BigDecimal.ZERO;

    @Column(name = "homework_assigned", nullable = false)
    private int homeworkAssigned = 0;

    @Column(name = "homework_completed", nullable = false)
    private int homeworkCompleted = 0;

    @Column(name = "test_name", length = 150)
    private String testName;

    @Column(name = "test_marks_obtained", precision = 6, scale = 2)
    private BigDecimal testMarksObtained;

    @Column(name = "test_max_marks", precision = 6, scale = 2)
    private BigDecimal testMaxMarks;

    @Column(name = "performance_rating", nullable = false, length = 40)
    private String performanceRating = "Good";

    @Column(name = "remarks", length = 500)
    private String remarks;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recorded_by_user_id")
    private User recordedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    public StudentStudyLog() {}

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Student getStudent() { return student; }
    public void setStudent(Student student) { this.student = student; }

    public LocalDate getStudyDate() { return studyDate; }
    public void setStudyDate(LocalDate studyDate) { this.studyDate = studyDate; }

    public String getSubjectName() { return subjectName; }
    public void setSubjectName(String subjectName) { this.subjectName = subjectName; }

    public BigDecimal getStudyHours() { return studyHours; }
    public void setStudyHours(BigDecimal studyHours) { this.studyHours = studyHours; }

    public int getHomeworkAssigned() { return homeworkAssigned; }
    public void setHomeworkAssigned(int homeworkAssigned) { this.homeworkAssigned = homeworkAssigned; }

    public int getHomeworkCompleted() { return homeworkCompleted; }
    public void setHomeworkCompleted(int homeworkCompleted) { this.homeworkCompleted = homeworkCompleted; }

    public String getTestName() { return testName; }
    public void setTestName(String testName) { this.testName = testName; }

    public BigDecimal getTestMarksObtained() { return testMarksObtained; }
    public void setTestMarksObtained(BigDecimal testMarksObtained) { this.testMarksObtained = testMarksObtained; }

    public BigDecimal getTestMaxMarks() { return testMaxMarks; }
    public void setTestMaxMarks(BigDecimal testMaxMarks) { this.testMaxMarks = testMaxMarks; }

    public String getPerformanceRating() { return performanceRating; }
    public void setPerformanceRating(String performanceRating) { this.performanceRating = performanceRating; }

    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }

    public User getRecordedBy() { return recordedBy; }
    public void setRecordedBy(User recordedBy) { this.recordedBy = recordedBy; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}

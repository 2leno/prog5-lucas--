package hei.school;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

import hei.school.domain.SubmissionWindow;

public class Exercise {

    private Long id;
    private Long teacherId;
    private String title;
    private String description;
    private double maxPoints;
    private LocalDate deadline;
    private Integer durationMinutes;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getTeacherId() {
        return teacherId;
    }

    public void setTeacherId(Long teacherId) {
        this.teacherId = teacherId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public double getMaxPoints() {
        return maxPoints;
    }

    public void setMaxPoints(double maxPoints) {
        this.maxPoints = maxPoints;
    }

    public LocalDate getDeadline() {
        return deadline;
    }

    public void setDeadline(LocalDate deadline) {
        this.deadline = deadline;
    }

    public Integer getDurationMinutes() {
        return durationMinutes;
    }

    public void setDurationMinutes(Integer durationMinutes) {
        this.durationMinutes = durationMinutes;
    }

    public static SubmissionWindow windowOf(Map<String, Object> row) {
        LocalDate deadline = row.get("deadline") == null ? null
                : ((java.sql.Date) row.get("deadline")).toLocalDate();
        Integer duration = row.get("duration_minutes") == null ? null
                : ((Number) row.get("duration_minutes")).intValue();
        return new SubmissionWindow(deadline, duration);
    }

    public static double gradeOn20(double rawPoints, double maxPoints, SubmissionWindow window,
            LocalDateTime submittedAt) {
        double grade = rawPoints / maxPoints * 20;
        long lateDays = window.daysLate(submittedAt);
        if (lateDays > 0) {
            double penalty = Math.min(lateDays * 0.10, 0.50);
            grade = grade * (1 - penalty);
        }
        if (grade < 0) {
            grade = 0;
        }
        return Math.round(grade * 10) / 10.0;
    }
}

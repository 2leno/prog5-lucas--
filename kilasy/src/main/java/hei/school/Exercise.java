package hei.school;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

public class Exercise {

    private Long id;
    private Long teacherId;
    private String title;
    private String description;
    private double maxPoints;
    private LocalDate deadline;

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

    public static double gradeOn20(double rawPoints, double maxPoints, LocalDate deadline, LocalDateTime submittedAt) {
        double grade = rawPoints / maxPoints * 20;
        long lateDays = 0;
        if (deadline != null && submittedAt != null) {
            lateDays = ChronoUnit.DAYS.between(deadline, submittedAt.toLocalDate());
        }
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

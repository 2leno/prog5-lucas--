package hei.school.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

public record SubmissionWindow(LocalDate deadline, Integer durationMinutes) {

    public SubmissionWindow {
        if (deadline == null && durationMinutes == null) {
            throw new IllegalArgumentException("A deadline, a duration, or both are required");
        }
        if (durationMinutes != null && durationMinutes <= 0) {
            throw new IllegalArgumentException("The duration must be positive");
        }
    }

    public boolean hasDeadline() {
        return deadline != null;
    }

    public boolean isTimed() {
        return durationMinutes != null;
    }

    public long daysLate(LocalDateTime submittedAt) {
        if (deadline == null) {
            return 0;
        }
        long days = ChronoUnit.DAYS.between(deadline, submittedAt.toLocalDate());
        return Math.max(0, days);
    }

    public boolean isLate(LocalDateTime submittedAt) {
        return daysLate(submittedAt) > 0;
    }

    public boolean isTimeOver(LocalDateTime startedAt, LocalDateTime now) {
        return durationMinutes != null && now.isAfter(startedAt.plusMinutes(durationMinutes));
    }

    public LocalDateTime endsAt(LocalDateTime startedAt) {
        return startedAt.plusMinutes(durationMinutes);
    }
}

package hei.school.application;

public interface GradeNotifier {

    void send(GradePublished event);

    default boolean isCritical() {
        return false;
    }
}

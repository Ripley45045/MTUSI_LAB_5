package edu.course.lab05;

public enum TaskStatus {
    NEW,
    READY,
    IN_PROGRESS,
    DONE;


    public static TaskStatus fromText(String text) {
        for (TaskStatus status : values()) {
            if (status.name().equals(text)) {
                return status;
            }
        }
        return null;
    }
}

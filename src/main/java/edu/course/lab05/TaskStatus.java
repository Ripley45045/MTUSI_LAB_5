package edu.course.lab05;

public enum TaskStatus {
    NEW,
    READY,
    IN_PROGRESS,
    DONE;

    /**
     * Строгий разбор: имя должно совпасть с константой точно (регистр важен).
     *
     * @return статус или null, если такого нет
     */
    public static TaskStatus fromText(String text) {
        for (TaskStatus status : values()) {
            if (status.name().equals(text)) {
                return status;
            }
        }
        return null;
    }
}

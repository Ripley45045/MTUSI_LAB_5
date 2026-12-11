package edu.course.lab05;

/** Профильная модель lab05: задача, прочитанная из файла. Неизменяемая. */
public final class ProjectTask {
    private final String id;
    private final String title;
    private final String category;
    private final int estimatedHours;
    private final TaskStatus status;

    public ProjectTask(String id, String title, String category, int estimatedHours, TaskStatus status) {
        this.id = requireText(id, "id");
        this.title = requireText(title, "title");
        this.category = requireText(category, "category");
        if (estimatedHours < 0) {
            throw new IllegalArgumentException("estimatedHours must not be negative");
        }
        if (status == null) {
            throw new IllegalArgumentException("status must not be null");
        }
        this.estimatedHours = estimatedHours;
        this.status = status;
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getCategory() {
        return category;
    }

    public int getEstimatedHours() {
        return estimatedHours;
    }

    public TaskStatus getStatus() {
        return status;
    }

    @Override
    public String toString() {
        return "ProjectTask{id=" + id + ", title=" + title + ", category=" + category
                + ", estimatedHours=" + estimatedHours + ", status=" + status + "}";
    }

    private static String requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be null or blank");
        }
        return value;
    }
}

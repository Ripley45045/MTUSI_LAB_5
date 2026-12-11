package edu.course.lab05;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Читает задачи из UTF-8 файла формата
 * {@code id;title;category;estimatedHours;status}.
 *
 * <ul>
 *   <li>ошибка источника (нет файла, нет доступа, битая кодировка, неверный заголовок)
 *       -> {@link DataLoadingException};</li>
 *   <li>ошибка одной записи -> {@link ValidationError} в результате, чтение продолжается.</li>
 * </ul>
 *
 * Класс ничего не печатает.
 */
public class TaskFileLoader {
    static final String EXPECTED_HEADER = "id;title;category;estimatedHours;status";
    private static final int FIELD_COUNT = 5;
    private static final String BOM = "﻿";

    public LoadResult load(Path path) {
        if (path == null) {
            throw new IllegalArgumentException("path must not be null");
        }
        List<String> lines = readLines(path);
        checkHeader(path, lines);

        List<ProjectTask> tasks = new ArrayList<>();
        List<ValidationError> errors = new ArrayList<>();
        for (int i = 1; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.isBlank()) {
                continue; // пустые строки пропускаем, но нумерация остается честной
            }
            parseRow(i + 1, line, tasks, errors);
        }
        return new LoadResult(tasks, errors);
    }

    private List<String> readLines(Path path) {
        try {
            // кодировка указана явно; MalformedInputException (подкласс IOException) тоже ошибка источника
            return Files.readAllLines(path, StandardCharsets.UTF_8);
        } catch (IOException | UncheckedIOException e) {
            throw new DataLoadingException("Cannot read " + path, e);
        }
    }

    private void checkHeader(Path path, List<String> lines) {
        if (lines.isEmpty()) {
            throw new DataLoadingException("File is empty, header is missing: " + path, null);
        }
        String header = lines.get(0);
        if (header.startsWith(BOM)) {
            header = header.substring(1); // файл, сохраненный «UTF-8 с BOM»
        }
        if (!EXPECTED_HEADER.equals(header.trim())) {
            throw new DataLoadingException(
                    "Unexpected header in " + path + ": '" + header + "', expected '" + EXPECTED_HEADER + "'",
                    null);
        }
    }

    private void parseRow(int lineNumber, String line, List<ProjectTask> tasks, List<ValidationError> errors) {
        // limit = -1: пустые поля в конце строки не отбрасываются
        String[] parts = line.split(";", -1);
        if (parts.length != FIELD_COUNT) {
            errors.add(new ValidationError(lineNumber, "row",
                    "expected " + FIELD_COUNT + " fields but found " + parts.length));
            return;
        }

        String id = parts[0].trim();
        String title = parts[1].trim();
        String category = parts[2].trim();
        String hoursText = parts[3].trim();
        String statusText = parts[4].trim();

        int before = errors.size();
        requireNotEmpty(lineNumber, "id", id, errors);
        requireNotEmpty(lineNumber, "title", title, errors);
        requireNotEmpty(lineNumber, "category", category, errors);

        int hours = 0;
        if (hoursText.isEmpty()) {
            errors.add(new ValidationError(lineNumber, "estimatedHours", "must not be empty"));
        } else {
            try {
                hours = Integer.parseInt(hoursText);
                if (hours < 0) {
                    errors.add(new ValidationError(lineNumber, "estimatedHours", "must not be negative: " + hours));
                }
            } catch (NumberFormatException e) {
                errors.add(new ValidationError(lineNumber, "estimatedHours", "not an integer: '" + hoursText + "'"));
            }
        }

        TaskStatus status = null;
        if (statusText.isEmpty()) {
            errors.add(new ValidationError(lineNumber, "status", "must not be empty"));
        } else {
            status = TaskStatus.fromText(statusText);
            if (status == null) {
                errors.add(new ValidationError(lineNumber, "status", "unknown status: '" + statusText + "'"));
            }
        }

        // объект создается и добавляется только если по этой строке нет ни одной ошибки
        if (errors.size() == before) {
            tasks.add(new ProjectTask(id, title, category, hours, status));
        }
    }

    private static void requireNotEmpty(int lineNumber, String field, String value, List<ValidationError> errors) {
        if (value.isEmpty()) {
            errors.add(new ValidationError(lineNumber, field, "must not be empty"));
        }
    }
}

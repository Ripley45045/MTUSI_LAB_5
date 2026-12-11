package edu.course.lab05;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.MalformedInputException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TaskFileLoaderTest {
    private static final String HEADER = "id;title;category;estimatedHours;status";

    @TempDir
    Path tempDir;

    private final TaskFileLoader loader = new TaskFileLoader();

    private Path write(String... lines) throws IOException {
        Path file = tempDir.resolve("tasks.csv");
        Files.write(file, List.of(lines), StandardCharsets.UTF_8);
        return file;
    }

    private static void assertError(ValidationError error, int line, String field) {
        assertEquals(line, error.getLineNumber());
        assertEquals(field, error.getField());
        assertNotNull(error.getMessage());
        assertFalse(error.getMessage().isBlank());
    }

    // ---------- корректные данные ----------

    @Test
    void loadsValidFile() throws IOException {
        Path file = write(HEADER,
                "T-101;Prepare release;backend;8;READY",
                "T-102;Write docs;docs;3;DONE");

        LoadResult result = loader.load(file);

        assertFalse(result.hasErrors());
        assertEquals(2, result.getTasks().size());
        ProjectTask first = result.getTasks().get(0);
        assertEquals("T-101", first.getId());
        assertEquals("Prepare release", first.getTitle());
        assertEquals("backend", first.getCategory());
        assertEquals(8, first.getEstimatedHours());
        assertEquals(TaskStatus.READY, first.getStatus());
        assertEquals(TaskStatus.DONE, result.getTasks().get(1).getStatus());
    }

    @Test
    void preservesCyrillicAndOtherUnicodeText() throws IOException {
        Path file = write(HEADER,
                "T-1;Подготовить релиз;бэкенд;5;NEW",
                "T-2;日本語のタスク;ドキュメント;2;READY");

        LoadResult result = loader.load(file);

        assertFalse(result.hasErrors());
        assertEquals("Подготовить релиз", result.getTasks().get(0).getTitle());
        assertEquals("бэкенд", result.getTasks().get(0).getCategory());
        assertEquals("日本語のタスク", result.getTasks().get(1).getTitle());
    }

    @Test
    void headerOnlyFileGivesEmptyResult() throws IOException {
        LoadResult result = loader.load(write(HEADER));

        assertTrue(result.getTasks().isEmpty());
        assertFalse(result.hasErrors());
    }

    @Test
    void blankLinesAreSkippedAndLineNumbersStayCorrect() throws IOException {
        Path file = write(HEADER, "", "T-1;A;c;1;NEW", "   ", "T-2;B;c;x;NEW");

        LoadResult result = loader.load(file);

        assertEquals(1, result.getTasks().size());
        assertEquals(1, result.getErrors().size());
        assertError(result.getErrors().get(0), 5, "estimatedHours");
    }

    @Test
    void acceptsFileWithUtf8Bom() throws IOException {
        Path file = tempDir.resolve("bom.csv");
        String text = "﻿" + HEADER + "\nT-1;A;c;1;NEW\n";
        Files.write(file, text.getBytes(StandardCharsets.UTF_8));

        LoadResult result = loader.load(file);

        assertFalse(result.hasErrors());
        assertEquals(1, result.getTasks().size());
    }

    @Test
    void trimsSpacesAroundFields() throws IOException {
        LoadResult result = loader.load(write(HEADER, " T-1 ; Title ; cat ; 7 ; READY "));

        assertFalse(result.hasErrors());
        assertEquals("T-1", result.getTasks().get(0).getId());
        assertEquals(7, result.getTasks().get(0).getEstimatedHours());
    }

    // ---------- ошибки записей ----------

    @Test
    void reportsEmptyField() throws IOException {
        LoadResult result = loader.load(write(HEADER, "T-1;;backend;8;READY"));

        assertTrue(result.getTasks().isEmpty());
        assertEquals(1, result.getErrors().size());
        assertError(result.getErrors().get(0), 2, "title");
    }

    @Test
    void reportsEmptyLastField() throws IOException {
        // split с limit = -1 не теряет пустое поле в конце строки
        LoadResult result = loader.load(write(HEADER, "T-1;Title;backend;8;"));

        assertEquals(1, result.getErrors().size());
        assertError(result.getErrors().get(0), 2, "status");
    }

    @Test
    void reportsInvalidNumber() throws IOException {
        LoadResult result = loader.load(write(HEADER, "T-1;Title;backend;eight;READY"));

        assertTrue(result.getTasks().isEmpty());
        assertError(result.getErrors().get(0), 2, "estimatedHours");
    }

    @Test
    void reportsNegativeNumberAsDomainViolation() throws IOException {
        LoadResult result = loader.load(write(HEADER, "T-1;Title;backend;-3;READY"));

        assertTrue(result.getTasks().isEmpty());
        assertError(result.getErrors().get(0), 2, "estimatedHours");
    }

    @Test
    void reportsUnknownStatus() throws IOException {
        LoadResult result = loader.load(write(HEADER, "T-1;Title;backend;8;SLEEPING"));

        assertTrue(result.getTasks().isEmpty());
        assertError(result.getErrors().get(0), 2, "status");
    }

    @Test
    void statusIsCaseSensitive() throws IOException {
        LoadResult result = loader.load(write(HEADER, "T-1;Title;backend;8;ready"));

        assertError(result.getErrors().get(0), 2, "status");
    }

    @Test
    void reportsTooFewColumns() throws IOException {
        LoadResult result = loader.load(write(HEADER, "T-1;Title;backend;8"));

        assertTrue(result.getTasks().isEmpty());
        assertError(result.getErrors().get(0), 2, "row");
    }

    @Test
    void reportsTooManyColumns() throws IOException {
        LoadResult result = loader.load(write(HEADER, "T-1;Title;backend;8;READY;extra"));

        assertTrue(result.getTasks().isEmpty());
        assertError(result.getErrors().get(0), 2, "row");
    }

    @Test
    void reportsEveryBadFieldOfOneLine() throws IOException {
        LoadResult result = loader.load(write(HEADER, "T-1;;backend;abc;WRONG"));

        assertEquals(3, result.getErrors().size());
        assertError(result.getErrors().get(0), 2, "title");
        assertError(result.getErrors().get(1), 2, "estimatedHours");
        assertError(result.getErrors().get(2), 2, "status");
    }

    @Test
    void keepsValidRowsAndReportsInvalidOnesTogether() throws IOException {
        Path file = write(HEADER,
                "T-1;Good one;backend;8;READY",   // 2: ok
                "T-2;Bad hours;backend;oops;NEW", // 3: ошибка
                "T-3;Good two;ui;2;DONE",         // 4: ok
                "T-4;Bad status;ui;1;UNKNOWN",    // 5: ошибка
                "T-5;Short row",                  // 6: ошибка
                "T-6;Good three;ops;5;NEW");      // 7: ok

        LoadResult result = loader.load(file);

        assertEquals(3, result.getTasks().size());
        assertEquals("T-1", result.getTasks().get(0).getId());
        assertEquals("T-3", result.getTasks().get(1).getId());
        assertEquals("T-6", result.getTasks().get(2).getId());
        assertEquals(3, result.getErrors().size());
        assertError(result.getErrors().get(0), 3, "estimatedHours");
        assertError(result.getErrors().get(1), 5, "status");
        assertError(result.getErrors().get(2), 6, "row");
    }

    // ---------- ошибки источника ----------

    @Test
    void missingFileThrowsDataLoadingExceptionWithCause() {
        Path missing = tempDir.resolve("no-such-file.csv");

        DataLoadingException ex = assertThrows(DataLoadingException.class, () -> loader.load(missing));

        assertTrue(ex.getMessage().contains("Cannot read"));
        assertTrue(ex.getMessage().contains("no-such-file.csv"));
        assertInstanceOf(NoSuchFileException.class, ex.getCause());
    }

    @Test
    void directoryInsteadOfFileIsSourceError() {
        DataLoadingException ex = assertThrows(DataLoadingException.class, () -> loader.load(tempDir));

        assertNotNull(ex.getCause());
    }

    @Test
    void invalidUtf8BytesAreSourceError() throws IOException {
        Path file = tempDir.resolve("latin1.csv");
        byte[] bytes = (HEADER + "\nT-1;café;c;1;NEW\n").getBytes(StandardCharsets.ISO_8859_1);
        Files.write(file, bytes);

        DataLoadingException ex = assertThrows(DataLoadingException.class, () -> loader.load(file));

        assertInstanceOf(MalformedInputException.class, ex.getCause());
    }

    @Test
    void wrongHeaderIsSourceError() throws IOException {
        Path file = write("id;name;category;hours;status", "T-1;A;c;1;NEW");

        assertThrows(DataLoadingException.class, () -> loader.load(file));
    }

    @Test
    void emptyFileIsSourceError() throws IOException {
        Path file = tempDir.resolve("empty.csv");
        Files.write(file, new byte[0]);

        assertThrows(DataLoadingException.class, () -> loader.load(file));
    }

    // ---------- контракт ----------

    @Test
    void loaderPrintsNothing() throws IOException {
        Path file = write(HEADER, "T-1;A;c;1;NEW", "broken");
        PrintStream oldOut = System.out;
        PrintStream oldErr = System.err;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        try {
            System.setOut(new PrintStream(out, true, StandardCharsets.UTF_8));
            System.setErr(new PrintStream(err, true, StandardCharsets.UTF_8));
            loader.load(file);
            try {
                loader.load(tempDir.resolve("missing.csv"));
            } catch (DataLoadingException expected) {
                // ожидаемо
            }
        } finally {
            System.setOut(oldOut);
            System.setErr(oldErr);
        }

        assertEquals(0, out.size());
        assertEquals(0, err.size());
    }

    @Test
    void resultListsCannotBeModifiedFromOutside() throws IOException {
        LoadResult result = loader.load(write(HEADER, "T-1;A;c;1;NEW"));

        List<ProjectTask> tasks = result.getTasks();
        assertThrows(UnsupportedOperationException.class, () -> tasks.add(null));
        assertThrows(UnsupportedOperationException.class, () -> result.getErrors().add(null));
    }

    @Test
    void loadResultCopiesInputLists() {
        List<ValidationError> errors = new ArrayList<>();
        errors.add(new ValidationError(2, "row", "x"));
        LoadResult result = new LoadResult(new ArrayList<>(), errors);

        errors.clear();

        assertEquals(1, result.getErrors().size());
    }

    @Test
    void nullPathIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> loader.load(null));
    }
}

package edu.course.lab05;

/** Ошибка источника данных: файл отсутствует, недоступен, не декодируется или имеет неверный заголовок. */
public final class DataLoadingException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public DataLoadingException(String message, Throwable cause) {
        super(message, cause);
    }
}

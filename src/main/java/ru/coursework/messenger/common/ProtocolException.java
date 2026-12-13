package ru.coursework.messenger.common;

/** Ошибка структуры или содержимого сетевого протокола. */
public class ProtocolException extends Exception {
    private static final long serialVersionUID = 1L;
    /**
     * Создаёт исключение протокола.
     *
     * @param message понятное описание ошибки
     */
    public ProtocolException(String message) {
        super(message);
    }

    /**
     * Создаёт исключение протокола с исходной причиной.
     *
     * @param message понятное описание ошибки
     * @param cause исходная ошибка
     */
    public ProtocolException(String message, Throwable cause) {
        super(message, cause);
    }
}

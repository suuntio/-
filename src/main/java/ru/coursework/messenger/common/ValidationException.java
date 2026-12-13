package ru.coursework.messenger.common;

/** Ожидаемая ошибка проверки пользовательских данных. */
public class ValidationException extends Exception {
    private static final long serialVersionUID = 1L;
    /**
     * Создаёт ошибку проверки.
     *
     * @param message сообщение для пользователя
     */
    public ValidationException(String message) {
        super(message);
    }
}

package ru.coursework.messenger.common;

import java.util.regex.Pattern;

/** Общие правила проверки пользовательских данных. */
public final class InputValidator {
    private static final Pattern USERNAME = Pattern.compile("[A-Za-zА-Яа-яЁё0-9_]{3,20}");

    /** Закрывает возможность создания экземпляров утилитного класса. */
    private InputValidator() {
    }

    /**
     * Проверяет имя пользователя.
     *
     * @param username имя пользователя
     * @throws ValidationException если имя не соответствует правилам
     */
    public static void validateUsername(String username) throws ValidationException {
        if (username == null || !USERNAME.matcher(username.trim()).matches()) {
            throw new ValidationException(
                    "Имя должно содержать 3–20 букв, цифр или символов подчёркивания");
        }
    }

    /**
     * Проверяет пароль.
     *
     * @param password пароль
     * @throws ValidationException если пароль слишком короткий или длинный
     */
    public static void validatePassword(String password) throws ValidationException {
        if (password == null || password.length() < 6 || password.length() > 100) {
            throw new ValidationException("Пароль должен содержать от 6 до 100 символов");
        }
    }

    /**
     * Проверяет текст сообщения.
     *
     * @param text текст
     * @param maxChars максимальная длина
     * @return текст без пробелов по краям
     * @throws ValidationException если текст пуст или слишком длинен
     */
    public static String validateMessage(String text, int maxChars) throws ValidationException {
        String normalized = text == null ? "" : text.trim();
        if (normalized.isEmpty()) {
            throw new ValidationException("Сообщение не должно быть пустым");
        }
        if (normalized.length() > maxChars) {
            throw new ValidationException(
                    "Сообщение превышает предел " + maxChars + " символов");
        }
        return normalized;
    }
}

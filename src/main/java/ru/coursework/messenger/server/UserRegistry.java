package ru.coursework.messenger.server;

import ru.coursework.messenger.common.InputValidator;
import ru.coursework.messenger.common.ValidationException;

import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Потокобезопасное хранилище учётных записей в памяти процесса. */
public final class UserRegistry {
    private final Map<String, Account> accounts;
    private final PasswordHasher passwordHasher;

    /** Создаёт пустой реестр пользователей. */
    public UserRegistry() {
        accounts = new ConcurrentHashMap<>();
        passwordHasher = new PasswordHasher();
    }

    /**
     * Регистрирует новое уникальное имя.
     *
     * @param username имя пользователя
     * @param password пароль
     * @return нормализованное отображаемое имя
     * @throws ValidationException при неверных данных или занятом имени
     */
    public String register(String username, char[] password) throws ValidationException {
        String normalized = normalize(username);
        InputValidator.validateUsername(normalized);
        InputValidator.validatePassword(new String(password));
        try {
            Account account = new Account(normalized, passwordHasher.hash(password));
            Account previous = accounts.putIfAbsent(accountKey(normalized), account);
            if (previous != null) {
                throw new ValidationException("Имя пользователя уже зарегистрировано");
            }
            return normalized;
        } catch (GeneralSecurityException exception) {
            throw new ValidationException("Не удалось безопасно обработать пароль");
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    /**
     * Проверяет учётные данные существующего пользователя.
     *
     * @param username имя пользователя
     * @param password пароль
     * @return сохранённое отображаемое имя
     * @throws ValidationException при неверных данных
     */
    public String authenticate(String username, char[] password) throws ValidationException {
        String normalized = normalize(username);
        Account account = accounts.get(accountKey(normalized));
        try {
            if (account == null || !passwordHasher.matches(password, account.password())) {
                throw new ValidationException("Неверное имя пользователя или пароль");
            }
            return account.username();
        } catch (GeneralSecurityException exception) {
            throw new ValidationException("Не удалось проверить пароль");
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    /**
     * Проверяет наличие имени без раскрытия данных учётной записи.
     *
     * @param username имя пользователя
     * @return {@code true}, если имя зарегистрировано
     */
    public boolean contains(String username) {
        return accounts.containsKey(accountKey(normalize(username)));
    }

    /**
     * Удаляет пробелы по краям.
     *
     * @param username исходное имя
     * @return нормализованное имя
     */
    private String normalize(String username) {
        return username == null ? "" : username.trim();
    }

    /**
     * Приводит имя к общему ключу для реестра и списка доступа.
     *
     * @param username нормализованное имя
     * @return имя в нижнем регистре
     */
    static String accountKey(String username) {
        return username.toLowerCase(Locale.ROOT);
    }

    /** Внутренняя учётная запись. */
    private record Account(String username, PasswordHasher.PasswordRecord password) {
        /**
         * Создаёт учётную запись.
         *
         * @param username отображаемое имя
         * @param password соль и хеш пароля
         */
        private Account {
        }
    }
}

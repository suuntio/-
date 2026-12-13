package ru.coursework.messenger.client;

import ru.coursework.messenger.common.ValidationException;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Настройки, которыми предварительно заполняется форма подключения клиента. */
public final class ClientConfig {
    private static final String DEFAULT_HOST = "127.0.0.1";
    private static final int DEFAULT_PORT = 5050;
    private static final int DEFAULT_MAX_MESSAGE_CHARS = 500;

    private final String host;
    private final int port;
    private final int maxMessageChars;

    /**
     * Сохраняет настройки формы подключения.
     *
     * @param host адрес сервера для подключения
     * @param port TCP-порт сервера
     * @param maxMessageChars максимальная длина сообщения
     */
    public ClientConfig(String host, int port, int maxMessageChars) {
        this.host = host;
        this.port = port;
        this.maxMessageChars = maxMessageChars;
    }

    /**
     * Загружает настройки клиента из общего UTF-8 properties-файла.
     *
     * <p>Порт клиента берётся из {@code client.port}, а при его отсутствии —
     * из {@code server.port}. Адрес {@code server.host=0.0.0.0} является
     * адресом прослушивания, поэтому для клиента преобразуется в localhost,
     * если отдельное свойство {@code client.host} не задано.</p>
     *
     * @param path путь к файлу конфигурации
     * @return проверенные настройки клиента
     * @throws IOException если файл невозможно прочитать
     * @throws ValidationException если настройка имеет недопустимое значение
     */
    public static ClientConfig load(Path path) throws IOException, ValidationException {
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            properties.load(reader);
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("Неверный формат файла настроек: " + exception.getMessage());
        }
        String host = resolveHost(properties);
        int port = parseInt(properties, "client.port", "server.port", DEFAULT_PORT);
        int maxMessageChars = parseInt(properties, "server.maxMessageChars", null,
                DEFAULT_MAX_MESSAGE_CHARS);
        validate(host, port, maxMessageChars);
        return new ClientConfig(host, port, maxMessageChars);
    }

    /**
     * Выбирает адрес назначения, не используя wildcard-адрес сервера как цель подключения.
     *
     * @param properties загруженные свойства
     * @return адрес для поля клиента
     */
    private static String resolveHost(Properties properties) {
        String clientHost = properties.getProperty("client.host");
        if (clientHost != null) {
            return clientHost.trim();
        }
        String serverHost = properties.getProperty("server.host", DEFAULT_HOST).trim();
        return isWildcardHost(serverHost) ? DEFAULT_HOST : serverHost;
    }

    /**
     * Проверяет, является ли адрес wildcard-адресом прослушивания.
     *
     * @param host проверяемый адрес
     * @return {@code true} для IPv4/IPv6 wildcard-адреса
     */
    private static boolean isWildcardHost(String host) {
        return "0.0.0.0".equals(host) || "::".equals(host) || "[::]".equals(host);
    }

    /**
     * Читает целое свойство с необязательным резервным ключом.
     *
     * @param properties загруженные свойства
     * @param primaryKey основной ключ
     * @param fallbackKey резервный ключ или {@code null}
     * @param defaultValue значение по умолчанию
     * @return разобранное целое число
     * @throws ValidationException если значение не является целым числом
     */
    private static int parseInt(
            Properties properties,
            String primaryKey,
            String fallbackKey,
            int defaultValue) throws ValidationException {
        String value = properties.getProperty(primaryKey);
        if (value == null && fallbackKey != null) {
            value = properties.getProperty(fallbackKey);
        }
        try {
            return value == null ? defaultValue : Integer.parseInt(value.trim());
        } catch (NumberFormatException exception) {
            throw new ValidationException("Параметр " + primaryKey + " должен быть целым числом");
        }
    }

    /**
     * Проверяет настройки формы подключения.
     *
     * @param host адрес сервера
     * @param port TCP-порт
     * @param maxMessageChars максимальная длина сообщения
     * @throws ValidationException если значение недопустимо
     */
    private static void validate(String host, int port, int maxMessageChars)
            throws ValidationException {
        if (host.isBlank() || isWildcardHost(host)) {
            throw new ValidationException("client.host должен быть адресом сервера, а не 0.0.0.0");
        }
        if (port < 1 || port > 65_535) {
            throw new ValidationException("Порт клиента должен быть в диапазоне 1–65535");
        }
        if (maxMessageChars < 1) {
            throw new ValidationException("Лимит сообщения должен быть положительным");
        }
    }

    /** @return адрес сервера для подключения */
    public String host() {
        return host;
    }

    /** @return TCP-порт сервера */
    public int port() {
        return port;
    }

    /** @return максимальная длина сообщения */
    public int maxMessageChars() {
        return maxMessageChars;
    }
}

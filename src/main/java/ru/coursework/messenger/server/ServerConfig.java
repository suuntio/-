package ru.coursework.messenger.server;

import ru.coursework.messenger.common.ValidationException;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.stream.Collectors;

/** Неизменяемая конфигурация сервера и правил доступа. */
public final class ServerConfig {
    private final String host;
    private final int port;
    private final int maxFrameBytes;
    private final int maxMessageChars;
    private final Map<String, LobbyDefinition> lobbies;

    /**
     * Создаёт конфигурацию сервера.
     *
     * @param host адрес прослушивания
     * @param port TCP-порт
     * @param maxFrameBytes лимит кадра
     * @param maxMessageChars лимит текста сообщения
     * @param lobbies определения лобби
     */
    public ServerConfig(
            String host,
            int port,
            int maxFrameBytes,
            int maxMessageChars,
            Map<String, LobbyDefinition> lobbies) {
        this.host = host;
        this.port = port;
        this.maxFrameBytes = maxFrameBytes;
        this.maxMessageChars = maxMessageChars;
        this.lobbies = Map.copyOf(lobbies);
    }

    /**
     * Загружает настройки из properties-файла и применяет параметры командной строки.
     *
     * @param path путь к файлу
     * @param hostOverride переопределение адреса или {@code null}
     * @param portOverride переопределение порта или {@code null}
     * @return проверенная конфигурация
     * @throws IOException если файл нельзя прочитать
     * @throws ValidationException если значения некорректны
     */
    public static ServerConfig load(Path path, String hostOverride, Integer portOverride)
            throws IOException, ValidationException {
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        String host = hostOverride == null
                ? properties.getProperty("server.host", "0.0.0.0").trim()
                : hostOverride.trim();
        int port = portOverride == null
                ? parseInt(properties, "server.port", 5050)
                : portOverride;
        int maxFrameBytes = parseInt(properties, "server.maxFrameBytes", 65_536);
        int maxMessageChars = parseInt(properties, "server.maxMessageChars", 500);
        validate(host, port, maxFrameBytes, maxMessageChars);
        Map<String, LobbyDefinition> lobbies = parseLobbies(properties);
        if (lobbies.isEmpty()) {
            throw new ValidationException("В конфигурации не задано ни одного лобби");
        }
        return new ServerConfig(host, port, maxFrameBytes, maxMessageChars, lobbies);
    }

    /**
     * Разбирает целочисленное свойство.
     *
     * @param properties свойства
     * @param key ключ
     * @param defaultValue значение по умолчанию
     * @return целое значение
     * @throws ValidationException если значение не является целым числом
     */
    private static int parseInt(Properties properties, String key, int defaultValue)
            throws ValidationException {
        try {
            return Integer.parseInt(properties.getProperty(key, String.valueOf(defaultValue)).trim());
        } catch (NumberFormatException exception) {
            throw new ValidationException("Параметр " + key + " должен быть целым числом");
        }
    }

    /**
     * Проверяет основные сетевые пределы.
     *
     * @param host адрес
     * @param port порт
     * @param maxFrameBytes лимит кадра
     * @param maxMessageChars лимит сообщения
     * @throws ValidationException при некорректном значении
     */
    private static void validate(String host, int port, int maxFrameBytes, int maxMessageChars)
            throws ValidationException {
        if (host.isBlank()) {
            throw new ValidationException("Адрес прослушивания не должен быть пустым");
        }
        if (port < 1 || port > 65_535) {
            throw new ValidationException("Порт должен быть в диапазоне 1–65535");
        }
        if (maxFrameBytes < 1024 || maxMessageChars < 1) {
            throw new ValidationException("Лимиты кадра и сообщения должны быть положительными");
        }
    }

    /**
     * Извлекает определения лобби из свойств.
     *
     * @param properties свойства сервера
     * @return карта лобби в порядке объявления
     */
    private static Map<String, LobbyDefinition> parseLobbies(Properties properties) {
        List<String> ids = properties.stringPropertyNames().stream()
                .filter(name -> name.startsWith("lobby.") && name.endsWith(".title"))
                .map(name -> name.substring("lobby.".length(), name.length() - ".title".length()))
                .sorted()
                .toList();
        Map<String, LobbyDefinition> result = new LinkedHashMap<>();
        ids.forEach(id -> result.put(id, createLobby(properties, id)));
        return result;
    }

    /**
     * Создаёт одно определение лобби.
     *
     * @param properties свойства
     * @param id идентификатор лобби
     * @return определение лобби
     */
    private static LobbyDefinition createLobby(Properties properties, String id) {
        String title = properties.getProperty("lobby." + id + ".title", id).trim();
        String rawMembers = properties.getProperty("lobby." + id + ".members", "");
        Set<String> members = Arrays.stream(rawMembers.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
        return new LobbyDefinition(id, title, members);
    }

    /** @return адрес прослушивания */
    public String host() {
        return host;
    }

    /** @return порт */
    public int port() {
        return port;
    }

    /** @return максимальный размер кадра */
    public int maxFrameBytes() {
        return maxFrameBytes;
    }

    /** @return максимальная длина текста */
    public int maxMessageChars() {
        return maxMessageChars;
    }

    /** @return неизменяемая карта лобби */
    public Map<String, LobbyDefinition> lobbies() {
        return lobbies;
    }
}

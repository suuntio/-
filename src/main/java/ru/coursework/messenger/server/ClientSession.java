package ru.coursework.messenger.server;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.coursework.messenger.common.InputValidator;
import ru.coursework.messenger.common.MessageCodec;
import ru.coursework.messenger.common.ProtocolException;
import ru.coursework.messenger.common.ProtocolMessage;
import ru.coursework.messenger.common.ValidationException;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.Socket;
import java.net.SocketException;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

/** Обрабатывает один клиентский TCP-сеанс. */
public final class ClientSession implements Runnable, AutoCloseable {
    private static final Logger LOGGER = LogManager.getLogger(ClientSession.class);
    private final Socket socket;
    private final MessengerServer server;
    private final UserRegistry users;
    private final LobbyService lobbies;
    private final MessageCodec codec;
    private final int maxMessageChars;
    private final DataInputStream input;
    private final DataOutputStream output;
    private final AtomicBoolean open;
    private volatile String username;
    private volatile String currentLobby;

    /**
     * Создаёт сеанс подключённого клиента.
     *
     * @param socket клиентский сокет
     * @param server сервер-владелец
     * @param users реестр пользователей
     * @param lobbies сервис лобби
     * @param codec сетевой кодек
     * @param maxMessageChars предел длины сообщения
     * @throws IOException если потоки сокета нельзя открыть
     */
    public ClientSession(
            Socket socket,
            MessengerServer server,
            UserRegistry users,
            LobbyService lobbies,
            MessageCodec codec,
            int maxMessageChars) throws IOException {
        this.socket = socket;
        this.server = server;
        this.users = users;
        this.lobbies = lobbies;
        this.codec = codec;
        this.maxMessageChars = maxMessageChars;
        input = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
        output = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
        open = new AtomicBoolean(true);
        username = "";
        currentLobby = "";
    }

    /** Читает запросы до отключения клиента или ошибки соединения. */
    @Override
    public void run() {
        try {
            while (open.get()) {
                handle(codec.read(input));
            }
        } catch (EOFException | SocketException exception) {
            LOGGER.info("Клиент {} отключился", remoteAddress());
        } catch (ProtocolException exception) {
            LOGGER.warn("Некорректный запрос от {}: {}", remoteAddress(), exception.getMessage());
            sendError(null, "BAD_REQUEST", exception.getMessage());
        } catch (IOException exception) {
            LOGGER.warn("Ошибка соединения с {}: {}", remoteAddress(), exception.getMessage());
        } catch (RuntimeException exception) {
            LOGGER.error("Неожиданная ошибка сеанса {}", remoteAddress(), exception);
        } finally {
            close();
        }
    }

    /**
     * Выбирает обработчик по типу запроса.
     *
     * @param request запрос клиента
     * @throws ProtocolException при неизвестной команде или недостающем поле
     */
    private void handle(ProtocolMessage request) throws ProtocolException {
        switch (request.type()) {
            case "REGISTER" -> register(request);
            case "LOGIN" -> login(request);
            case "LIST_LOBBIES" -> listLobbies(request);
            case "JOIN_LOBBY" -> joinLobby(request);
            case "SEND_MESSAGE" -> sendMessage(request);
            case "LEAVE_LOBBY" -> leaveLobby(request);
            case "PING" -> sendResponse(request, "PONG", Map.of());
            case "DISCONNECT" -> disconnect(request);
            default -> throw new ProtocolException("Неизвестный тип запроса: " + request.type());
        }
    }

    /**
     * Регистрирует и сразу аутентифицирует пользователя.
     *
     * @param request запрос регистрации
     * @throws ProtocolException при недостающем поле
     */
    private void register(ProtocolMessage request) throws ProtocolException {
        if (!username.isEmpty()) {
            sendError(request, "ALREADY_AUTHENTICATED", "Соединение уже связано с пользователем");
            return;
        }
        try {
            username = users.register(
                    request.required("username"), request.required("password").toCharArray());
            LOGGER.info("Зарегистрирован пользователь {} с адреса {}", username, remoteAddress());
            sendResponse(request, "AUTH_OK", Map.of("username", username, "mode", "REGISTER"));
        } catch (ValidationException exception) {
            LOGGER.info("Регистрация отклонена для {}: {}",
                    remoteAddress(), exception.getMessage());
            sendError(request, "REGISTRATION_FAILED", exception.getMessage());
        }
    }

    /**
     * Аутентифицирует существующую учётную запись.
     *
     * @param request запрос входа
     * @throws ProtocolException при недостающем поле
     */
    private void login(ProtocolMessage request) throws ProtocolException {
        if (!username.isEmpty()) {
            sendError(request, "ALREADY_AUTHENTICATED", "Соединение уже связано с пользователем");
            return;
        }
        try {
            username = users.authenticate(
                    request.required("username"), request.required("password").toCharArray());
            LOGGER.info("Вход пользователя {} с адреса {}", username, remoteAddress());
            sendResponse(request, "AUTH_OK", Map.of("username", username, "mode", "LOGIN"));
        } catch (ValidationException exception) {
            LOGGER.info("Вход отклонён для {}: {}", remoteAddress(), exception.getMessage());
            sendError(request, "LOGIN_FAILED", exception.getMessage());
        }
    }

    /**
     * Возвращает список разрешённых лобби.
     *
     * @param request запрос списка
     */
    private void listLobbies(ProtocolMessage request) {
        if (!requireAuthenticated(request)) {
            return;
        }
        String encoded = lobbies.availableFor(username).stream()
                .map(lobby -> lobby.id() + "=" + lobby.title())
                .collect(Collectors.joining("\n"));
        sendResponse(request, "LOBBY_LIST", Map.of("lobbies", encoded));
    }

    /**
     * Вводит пользователя в лобби после серверной проверки ACL.
     *
     * @param request запрос входа
     * @throws ProtocolException при отсутствии lobby
     */
    private void joinLobby(ProtocolMessage request) throws ProtocolException {
        if (!requireAuthenticated(request)) {
            return;
        }
        String lobbyId = request.required("lobby");
        if (lobbies.find(lobbyId).isEmpty()) {
            sendError(request, "LOBBY_NOT_FOUND", "Лобби не существует");
            return;
        }
        if (!lobbies.canAccess(lobbyId, username)) {
            LOGGER.warn("Отказ в доступе: пользователь {}, лобби {}", username, lobbyId);
            sendError(request, "ACCESS_DENIED", "Доступ к лобби запрещён");
            return;
        }
        currentLobby = lobbyId;
        LOGGER.info("Пользователь {} вошёл в лобби {}", username, lobbyId);
        sendResponse(request, "JOINED", Map.of("lobby", lobbyId));
    }

    /**
     * Проверяет автора, лобби, права и текст, затем инициирует доставку.
     *
     * @param request запрос отправки
     * @throws ProtocolException при отсутствии поля
     */
    private void sendMessage(ProtocolMessage request) throws ProtocolException {
        if (!requireAuthenticated(request)) {
            return;
        }
        if (request.data().containsKey("author") || request.data().containsKey("username")) {
            LOGGER.warn("Попытка подмены автора пользователем {}", username);
            sendError(request, "AUTHOR_FORBIDDEN", "Автор определяется сервером по соединению");
            return;
        }
        String lobbyId = request.required("lobby");
        if (!lobbyId.equals(currentLobby)) {
            sendError(request, "NOT_IN_LOBBY", "Сначала войдите в указанное лобби");
            return;
        }
        if (!lobbies.canAccess(lobbyId, username)) {
            currentLobby = "";
            LOGGER.warn("Отправка запрещена: пользователь {}, лобби {}", username, lobbyId);
            sendError(request, "ACCESS_DENIED", "Право на отправку отсутствует");
            return;
        }
        try {
            String text = InputValidator.validateMessage(
                    request.required("text"), maxMessageChars);
            server.broadcast(lobbyId, username, text);
            sendResponse(request, "SENT", Map.of("lobby", lobbyId));
        } catch (ValidationException exception) {
            sendError(request, "INVALID_MESSAGE", exception.getMessage());
        }
    }

    /**
     * Покидает текущее лобби.
     *
     * @param request запрос выхода
     */
    private void leaveLobby(ProtocolMessage request) {
        currentLobby = "";
        sendResponse(request, "LEFT", Map.of());
    }

    /**
     * Отправляет подтверждение и завершает сеанс.
     *
     * @param request запрос отключения
     */
    private void disconnect(ProtocolMessage request) {
        sendResponse(request, "BYE", Map.of());
        close();
    }

    /**
     * Требует привязки соединения к учётной записи.
     *
     * @param request исходный запрос
     * @return {@code true}, если пользователь аутентифицирован
     */
    private boolean requireAuthenticated(ProtocolMessage request) {
        if (username.isEmpty()) {
            sendError(request, "AUTH_REQUIRED", "Сначала зарегистрируйтесь или войдите");
            return false;
        }
        return true;
    }

    /**
     * Отправляет обычный ответ.
     *
     * @param request запрос
     * @param type тип ответа
     * @param data поля ответа
     */
    private void sendResponse(ProtocolMessage request, String type, Map<String, String> data) {
        sendEvent(ProtocolMessage.response(request, type, data));
    }

    /**
     * Отправляет структурированную ошибку.
     *
     * @param request запрос или {@code null}
     * @param code машинный код
     * @param message понятное описание
     */
    private void sendError(ProtocolMessage request, String code, String message) {
        ProtocolMessage error = request == null
                ? new ProtocolMessage("ERROR", "", Map.of("code", code, "message", message))
                : ProtocolMessage.response(
                        request, "ERROR", Map.of("code", code, "message", message));
        sendEvent(error);
    }

    /**
     * Потокобезопасно отправляет событие клиенту.
     *
     * @param message сообщение
     */
    public void sendEvent(ProtocolMessage message) {
        if (!open.get()) {
            return;
        }
        synchronized (output) {
            try {
                codec.write(output, message);
            } catch (IOException | ProtocolException exception) {
                LOGGER.warn("Не удалось отправить данные клиенту {}: {}",
                        remoteAddress(), exception.getMessage());
                close();
            }
        }
    }

    /**
     * Проверяет членство сеанса в лобби.
     *
     * @param lobbyId лобби
     * @return {@code true}, если пользователь вошёл в это лобби
     */
    public boolean isMemberOf(String lobbyId) {
        return !username.isEmpty() && lobbyId.equals(currentLobby);
    }

    /** @return имя аутентифицированного пользователя или пустая строка */
    public String username() {
        return username;
    }

    /** @return адрес клиента для журнала */
    private String remoteAddress() {
        return String.valueOf(socket.getRemoteSocketAddress());
    }

    /** Закрывает сокет, потоки и удаляет сеанс из сервера. */
    @Override
    public void close() {
        if (!open.getAndSet(false)) {
            return;
        }
        server.remove(this);
        try {
            socket.close();
        } catch (IOException exception) {
            LOGGER.debug("Ошибка закрытия сокета {}: {}", remoteAddress(), exception.getMessage());
        }
    }
}

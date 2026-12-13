package ru.coursework.messenger.server;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.coursework.messenger.common.MessageCodec;
import ru.coursework.messenger.common.ProtocolMessage;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;

/** Многопоточный TCP-сервер мессенджера. */
public final class MessengerServer implements AutoCloseable {
    private static final Logger LOGGER = LogManager.getLogger(MessengerServer.class);
    private final ServerConfig config;
    private final UserRegistry userRegistry;
    private final LobbyService lobbyService;
    private final MessageCodec codec;
    private final Set<ClientSession> sessions;
    private final ExecutorService clientExecutor;
    private final AtomicBoolean running;
    private volatile ServerSocket serverSocket;

    /**
     * Создаёт сервер с пустым реестром пользователей.
     *
     * @param config конфигурация сервера
     */
    public MessengerServer(ServerConfig config) {
        this.config = config;
        userRegistry = new UserRegistry();
        lobbyService = new LobbyService(config.lobbies());
        codec = new MessageCodec(config.maxFrameBytes());
        sessions = ConcurrentHashMap.newKeySet();
        clientExecutor = Executors.newCachedThreadPool();
        running = new AtomicBoolean(false);
    }

    /**
     * Запускает цикл приёма соединений в текущем потоке.
     *
     * @throws IOException если адрес нельзя открыть или произошла ошибка приёма
     */
    public void start() throws IOException {
        if (clientExecutor.isShutdown()) {
            throw new IllegalStateException("Для повторного запуска создайте новый сервер");
        }
        if (!running.compareAndSet(false, true)) {
            throw new IllegalStateException("Сервер уже запущен");
        }
        try (ServerSocket listeningSocket = new ServerSocket()) {
            serverSocket = listeningSocket;
            listeningSocket.bind(new InetSocketAddress(config.host(), config.port()));
            LOGGER.info("Сервер запущен на {}:{}; лобби: {}",
                    config.host(), localPort(), config.lobbies().keySet());
            acceptClients(listeningSocket);
        } finally {
            running.set(false);
            serverSocket = null;
            closeSessions();
            clientExecutor.shutdownNow();
        }
    }

    /**
     * Принимает клиентов, пока сервер не остановлен.
     *
     * @param listeningSocket открытый серверный сокет
     * @throws IOException при неожиданной ошибке accept
     */
    private void acceptClients(ServerSocket listeningSocket) throws IOException {
        while (running.get()) {
            try {
                startSession(listeningSocket.accept());
            } catch (IOException exception) {
                if (running.get()) {
                    throw exception;
                }
            }
        }
    }

    /**
     * Запускает сеанс. Ошибка настройки принятого сокета затрагивает только этот сеанс.
     *
     * @param socket принятое подключение
     */
    private void startSession(Socket socket) {
        ClientSession session;
        try {
            socket.setTcpNoDelay(true);
            session = new ClientSession(
                    socket, this, userRegistry, lobbyService, codec, config.maxMessageChars());
        } catch (IOException exception) {
            LOGGER.warn("Не удалось открыть сеанс {}: {}",
                    socket.getRemoteSocketAddress(), exception.getMessage());
            try {
                socket.close();
            } catch (IOException closeError) {
                LOGGER.debug("Ошибка закрытия клиентского сокета: {}", closeError.getMessage());
            }
            return;
        }
        sessions.add(session);
        try {
            clientExecutor.execute(session);
            LOGGER.info("Подключение клиента {}", socket.getRemoteSocketAddress());
        } catch (RejectedExecutionException exception) {
            session.close();
            if (running.get()) {
                LOGGER.warn("Не удалось запустить сеанс {}", socket.getRemoteSocketAddress(), exception);
            }
        }
    }

    /**
     * Доставляет сообщение только участникам указанного разрешённого лобби.
     *
     * @param lobbyId идентификатор лобби
     * @param author автор, определённый по соединению
     * @param text проверенный текст
     */
    public void broadcast(String lobbyId, String author, String text) {
        ProtocolMessage event = new ProtocolMessage("MESSAGE", "", Map.of(
                "lobby", lobbyId,
                "author", author,
                "text", text,
                "timestamp", Instant.now().toString()));
        sessions.stream()
                .filter(session -> session.isMemberOf(lobbyId))
                .filter(session -> lobbyService.canAccess(lobbyId, session.username()))
                .forEach(session -> session.sendEvent(event));
    }

    /**
     * Удаляет завершившийся сеанс.
     *
     * @param session сеанс клиента
     */
    public void remove(ClientSession session) {
        sessions.remove(session);
    }

    /**
     * Возвращает фактически открытый порт, включая случай port=0 в тестах.
     *
     * @return локальный порт или настроенный порт до запуска
     */
    public int localPort() {
        ServerSocket socket = serverSocket;
        return socket == null || !socket.isBound() ? config.port() : socket.getLocalPort();
    }

    /** @return {@code true}, пока сервер принимает подключения */
    public boolean isRunning() {
        return running.get();
    }

    /** Останавливает сервер и закрывает активные соединения. */
    public void stop() {
        if (!running.getAndSet(false)) {
            return;
        }
        ServerSocket socket = serverSocket;
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException exception) {
                LOGGER.warn("Ошибка закрытия серверного сокета: {}", exception.getMessage());
            }
        }
        closeSessions();
        clientExecutor.shutdownNow();
        LOGGER.info("Сервер остановлен");
    }

    /** Закрывает активные сеансы, допускающие удаление во время обхода. */
    private void closeSessions() {
        sessions.forEach(ClientSession::close);
        sessions.clear();
    }

    /** Закрывает сервер. */
    @Override
    public void close() {
        stop();
    }
}

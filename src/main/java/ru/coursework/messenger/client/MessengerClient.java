package ru.coursework.messenger.client;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.coursework.messenger.common.MessageCodec;
import ru.coursework.messenger.common.ProtocolException;
import ru.coursework.messenger.common.ProtocolMessage;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

/** Сетевой клиент, не зависящий от графического интерфейса. */
public final class MessengerClient implements AutoCloseable {
    private static final Logger LOGGER = LogManager.getLogger(MessengerClient.class);
    private static final int CONNECT_TIMEOUT_MILLIS = 5_000;
    private final MessageCodec codec;
    private final ClientListener listener;
    private final AtomicBoolean connected;
    private Socket socket;
    private DataInputStream input;
    private DataOutputStream output;
    private Thread readerThread;

    /**
     * Сохраняет получателя сетевых событий.
     *
     * @param listener получатель сетевых событий
     */
    public MessengerClient(ClientListener listener) {
        this.listener = Objects.requireNonNull(listener, "listener");
        codec = new MessageCodec(65_536);
        connected = new AtomicBoolean(false);
    }

    /**
     * Подключается, проверяет ответ сервера мессенджера и запускает фоновое чтение.
     *
     * @param host адрес сервера
     * @param port порт сервера
     * @throws IOException если соединение или проверка сервера завершились ошибкой
     */
    public void connect(String host, int port) throws IOException {
        if (connected.get()) {
            throw new IllegalStateException("Клиент уже подключён");
        }
        Socket newSocket = new Socket();
        try {
            newSocket.connect(new InetSocketAddress(host, port), CONNECT_TIMEOUT_MILLIS);
            newSocket.setTcpNoDelay(true);
            DataInputStream newInput = new DataInputStream(
                    new BufferedInputStream(newSocket.getInputStream()));
            DataOutputStream newOutput = new DataOutputStream(
                    new BufferedOutputStream(newSocket.getOutputStream()));
            verifyServer(newSocket, newInput, newOutput);
            socket = newSocket;
            input = newInput;
            output = newOutput;
            connected.set(true);
            readerThread = new Thread(this::readLoop, "messenger-client-reader");
            readerThread.setDaemon(true);
            readerThread.start();
            LOGGER.info("Подключение к {}:{} установлено", host, port);
        } catch (IOException exception) {
            try {
                newSocket.close();
            } catch (IOException closeError) {
                exception.addSuppressed(closeError);
            }
            throw exception;
        }
    }

    /**
     * Подтверждает прикладное соединение по ответу PONG на запрос с тем же идентификатором.
     *
     * @param connection новый сокет
     * @param responseInput поток ответов
     * @param requestOutput поток запросов
     * @throws IOException если сервер не прошёл проверку
     */
    private void verifyServer(Socket connection, DataInputStream responseInput,
                              DataOutputStream requestOutput) throws IOException {
        connection.setSoTimeout(CONNECT_TIMEOUT_MILLIS);
        ProtocolMessage ping = ProtocolMessage.request("PING", Map.of());
        ProtocolMessage response;
        try {
            codec.write(requestOutput, ping);
            response = codec.read(responseInput);
        } catch (SocketTimeoutException exception) {
            throw new IOException("Сервер мессенджера не ответил на проверку", exception);
        } catch (EOFException | SocketException exception) {
            throw new IOException("Соединение закрыто до ответа сервера мессенджера", exception);
        } catch (ProtocolException exception) {
            throw new IOException("Получен некорректный ответ на проверку сервера", exception);
        }
        if (!"PONG".equals(response.type()) || !ping.requestId().equals(response.requestId())) {
            throw new IOException("Сервер не подтвердил соединение по протоколу мессенджера");
        }
        connection.setSoTimeout(0);
    }

    /** Читает серверные события вне потока JavaFX. */
    private void readLoop() {
        String reason = "Соединение с сервером закрыто";
        try {
            while (connected.get()) {
                listener.onMessage(codec.read(input));
            }
        } catch (EOFException | SocketException exception) {
            reason = "Сервер закрыл соединение";
            LOGGER.info(reason);
        } catch (IOException | ProtocolException exception) {
            reason = "Ошибка соединения: " + exception.getMessage();
            LOGGER.warn(reason);
        } catch (RuntimeException exception) {
            reason = "Ошибка обработки ответа сервера";
            LOGGER.error(reason, exception);
        } finally {
            boolean notify = connected.getAndSet(false);
            closeSocket();
            if (notify) {
                listener.onDisconnected(reason);
            }
        }
    }

    /**
     * Отправляет запрос регистрации.
     *
     * @param username имя
     * @param password пароль
     * @throws IOException при ошибке сети
     * @throws ProtocolException при ошибке кодирования
     */
    public void register(String username, String password) throws IOException, ProtocolException {
        send(ProtocolMessage.request("REGISTER", Map.of(
                "username", username,
                "password", password)));
    }

    /**
     * Отправляет запрос входа.
     *
     * @param username имя
     * @param password пароль
     * @throws IOException при ошибке сети
     * @throws ProtocolException при ошибке кодирования
     */
    public void login(String username, String password) throws IOException, ProtocolException {
        send(ProtocolMessage.request("LOGIN", Map.of(
                "username", username,
                "password", password)));
    }

    /**
     * Запрашивает разрешённые лобби.
     *
     * @throws IOException при ошибке сети
     * @throws ProtocolException при ошибке кодирования
     */
    public void requestLobbies() throws IOException, ProtocolException {
        send(ProtocolMessage.request("LIST_LOBBIES", Map.of()));
    }

    /**
     * Запрашивает вход в лобби.
     *
     * @param lobbyId идентификатор
     * @throws IOException при ошибке сети
     * @throws ProtocolException при ошибке кодирования
     */
    public void joinLobby(String lobbyId) throws IOException, ProtocolException {
        send(ProtocolMessage.request("JOIN_LOBBY", Map.of("lobby", lobbyId)));
    }

    /**
     * Отправляет текст в текущее лобби без поля автора.
     *
     * @param lobbyId лобби
     * @param text текст
     * @throws IOException при ошибке сети
     * @throws ProtocolException при ошибке кодирования
     */
    public void sendMessage(String lobbyId, String text) throws IOException, ProtocolException {
        send(ProtocolMessage.request("SEND_MESSAGE", Map.of(
                "lobby", lobbyId,
                "text", text)));
    }

    /**
     * Записывает запрос в сокет. Блокировка сохраняет границы кадров.
     *
     * @param message сообщение
     * @throws IOException при ошибке сети
     * @throws ProtocolException при ошибке кодирования
     */
    public void send(ProtocolMessage message) throws IOException, ProtocolException {
        if (!connected.get() || output == null) {
            throw new IOException("Нет соединения с сервером");
        }
        synchronized (output) {
            codec.write(output, message);
        }
    }

    /** @return {@code true}, если сокет активен */
    public boolean isConnected() {
        return connected.get();
    }

    /** Закрывает соединение и освобождает ресурсы. */
    @Override
    public void close() {
        if (connected.get()) {
            try {
                send(ProtocolMessage.request("DISCONNECT", Map.of()));
            } catch (IOException | ProtocolException exception) {
                LOGGER.debug("Не удалось отправить DISCONNECT: {}", exception.getMessage());
            }
        }
        connected.set(false);
        closeSocket();
    }

    /** Закрывает сокет без повторного уведомления интерфейса. */
    private void closeSocket() {
        Socket currentSocket = socket;
        if (currentSocket != null) {
            try {
                currentSocket.close();
            } catch (IOException exception) {
                LOGGER.debug("Ошибка закрытия клиентского сокета: {}", exception.getMessage());
            }
        }
    }
}

package ru.coursework.messenger.client;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.coursework.messenger.common.ProtocolException;
import ru.coursework.messenger.common.ProtocolMessage;
import ru.coursework.messenger.common.ValidationException;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;

/** JavaFX-интерфейс клиента мессенджера. */
public final class MessengerClientApplication extends Application implements ClientListener {
    private static final Logger LOGGER = LogManager.getLogger(MessengerClientApplication.class);
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss")
            .withZone(ZoneId.systemDefault());
    private final TextField hostField = new TextField();
    private final TextField portField = new TextField();
    private final TextField usernameField = new TextField();
    private final PasswordField passwordField = new PasswordField();
    private final Button connectButton = new Button("Подключиться");
    private final Button registerButton = new Button("Регистрация");
    private final Button loginButton = new Button("Войти");
    private final ComboBox<LobbyItem> lobbyBox = new ComboBox<>();
    private final TextField manualLobbyField = new TextField();
    private final Button joinButton = new Button("Войти в лобби");
    private final TextArea historyArea = new TextArea();
    private final TextField messageField = new TextField();
    private final Button sendButton = new Button("Отправить");
    private final Label statusLabel = new Label("Не подключено");
    private MessengerClient client;
    private String currentLobby = "";

    /** Создаёт JavaFX-приложение с неактивным сетевым клиентом. */
    public MessengerClientApplication() {
    }

    /**
     * Строит сцену и показывает главное окно.
     *
     * @param stage главное окно
     */
    @Override
    public void start(Stage stage) {
        client = new MessengerClient(this);
        configureControls();
        loadConnectionDefaults();
        BorderPane root = new BorderPane();
        root.setPadding(new Insets(12));
        root.setTop(createConnectionPanel());
        root.setCenter(createChatPanel());
        root.setBottom(statusLabel);
        BorderPane.setMargin(statusLabel, new Insets(8, 0, 0, 0));
        Scene scene = new Scene(root, 820, 620);
        stage.setTitle("TCP Lobby Messenger — вариант 21");
        stage.setScene(scene);
        stage.setMinWidth(720);
        stage.setMinHeight(520);
        stage.show();
        updateState(false, false);
    }

    /** Настраивает подсказки, размеры и обработчики элементов. */
    private void configureControls() {
        hostField.setPromptText("Адрес сервера");
        portField.setPromptText("Порт");
        usernameField.setPromptText("Имя пользователя");
        passwordField.setPromptText("Пароль (не менее 6 символов)");
        manualLobbyField.setPromptText("ID для проверки доступа, например secret");
        messageField.setPromptText("Введите сообщение (до 500 символов)");
        historyArea.setEditable(false);
        historyArea.setWrapText(true);
        lobbyBox.setPromptText("Разрешённое лобби");
        lobbyBox.setMaxWidth(Double.MAX_VALUE);
        connectButton.setOnAction(event -> connect());
        registerButton.setOnAction(event -> authenticate(true));
        loginButton.setOnAction(event -> authenticate(false));
        joinButton.setOnAction(event -> joinLobby());
        sendButton.setOnAction(event -> sendMessage());
        messageField.setOnAction(event -> sendMessage());
        lobbyBox.setOnAction(event -> copySelectedLobby());
    }

    /** Загружает адрес, порт и лимит сообщения из общего файла конфигурации. */
    private void loadConnectionDefaults() {
        Path path = Path.of(System.getProperty(
                "messenger.config", Path.of("config", "server.properties").toString()));
        try {
            ClientConfig config = ClientConfig.load(path);
            hostField.setText(config.host());
            portField.setText(String.valueOf(config.port()));
            messageField.setPromptText(
                    "Введите сообщение (до " + config.maxMessageChars() + " символов)");
            LOGGER.info("Настройки клиента загружены из {}: {}:{}",
                    path, config.host(), config.port());
        } catch (IOException | ValidationException exception) {
            hostField.setText("127.0.0.1");
            portField.setText("5050");
            LOGGER.warn("Не удалось загрузить настройки клиента из {}: {}. "
                    + "Используются 127.0.0.1:5050", path, exception.getMessage());
            status("Конфигурация клиента не прочитана; используются 127.0.0.1:5050");
        }
    }

    /**
     * Создаёт панель подключения и аутентификации.
     *
     * @return готовая панель
     */
    private VBox createConnectionPanel() {
        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);
        grid.addRow(0, new Label("Сервер:"), hostField, new Label("Порт:"), portField, connectButton);
        grid.addRow(1, new Label("Пользователь:"), usernameField,
                new Label("Пароль:"), passwordField, registerButton, loginButton);
        GridPane.setHgrow(hostField, Priority.ALWAYS);
        GridPane.setHgrow(usernameField, Priority.ALWAYS);
        portField.setPrefColumnCount(6);
        VBox box = new VBox(8, new Label("Подключение и учётная запись"), grid);
        box.setPadding(new Insets(0, 0, 12, 0));
        return box;
    }

    /**
     * Создаёт панель выбора лобби, истории и отправки.
     *
     * @return готовая панель
     */
    private VBox createChatPanel() {
        HBox lobbyRow = new HBox(8, new Label("Лобби:"), lobbyBox,
                manualLobbyField, joinButton);
        lobbyRow.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(lobbyBox, Priority.ALWAYS);
        HBox.setHgrow(manualLobbyField, Priority.ALWAYS);
        HBox messageRow = new HBox(8, messageField, sendButton);
        HBox.setHgrow(messageField, Priority.ALWAYS);
        VBox result = new VBox(8, lobbyRow, new Label("Сообщения текущего сеанса:"),
                historyArea, messageRow);
        VBox.setVgrow(historyArea, Priority.ALWAYS);
        return result;
    }

    /** Подключается в фоновом потоке, чтобы не блокировать JavaFX. */
    private void connect() {
        connectButton.setDisable(true);
        status("Проверка соединения с сервером...");
        String host = hostField.getText().trim();
        String portText = portField.getText().trim();
        Thread thread = new Thread(() -> {
            try {
                int port = Integer.parseInt(portText);
                if (port < 1 || port > 65_535) {
                    throw new IllegalArgumentException("Порт должен быть в диапазоне 1–65535");
                }
                client.connect(host, port);
                Platform.runLater(() -> {
                    if (client.isConnected()) {
                        status("Соединение установлено. Зарегистрируйтесь или войдите.");
                        updateState(true, false);
                    }
                });
            } catch (NumberFormatException exception) {
                showLocalError("Порт должен быть целым числом");
            } catch (IllegalArgumentException | IOException exception) {
                showLocalError("Не удалось подключиться: " + exception.getMessage());
            }
        }, "client-connect");
        thread.setDaemon(true);
        thread.start();
    }

    /**
     * Отправляет регистрацию или вход.
     *
     * @param register {@code true} для регистрации
     */
    private void authenticate(boolean register) {
        runNetworkAction(() -> {
            if (register) {
                client.register(usernameField.getText(), passwordField.getText());
            } else {
                client.login(usernameField.getText(), passwordField.getText());
            }
        });
        passwordField.clear();
    }

    /** Копирует ID выбранного лобби в поле ручной проверки. */
    private void copySelectedLobby() {
        LobbyItem selected = lobbyBox.getValue();
        if (selected != null) {
            manualLobbyField.setText(selected.id());
        }
    }

    /** Отправляет запрос входа в выбранное или вручную указанное лобби. */
    private void joinLobby() {
        String lobbyId = manualLobbyField.getText().trim();
        if (lobbyId.isEmpty()) {
            showLocalError("Выберите лобби или укажите его ID");
            return;
        }
        runNetworkAction(() -> client.joinLobby(lobbyId));
    }

    /** Проверяет состояние интерфейса и отправляет сообщение. */
    private void sendMessage() {
        if (currentLobby.isEmpty()) {
            showLocalError("Сначала войдите в лобби");
            return;
        }
        String text = messageField.getText();
        runNetworkAction(() -> client.sendMessage(currentLobby, text));
        messageField.clear();
    }

    /**
     * Выполняет короткую запись в сокет и показывает ожидаемую ошибку.
     *
     * @param action сетевое действие
     */
    private void runNetworkAction(NetworkAction action) {
        try {
            action.run();
        } catch (IOException | ProtocolException exception) {
            showLocalError("Ошибка отправки: " + exception.getMessage());
        }
    }

    /**
     * Передаёт принятое сообщение в поток JavaFX.
     *
     * @param message сообщение сервера
     */
    @Override
    public void onMessage(ProtocolMessage message) {
        Platform.runLater(() -> handleServerMessage(message));
    }

    /**
     * Обновляет интерфейс по типу серверного события.
     *
     * @param message серверное сообщение
     */
    private void handleServerMessage(ProtocolMessage message) {
        switch (message.type()) {
            case "AUTH_OK" -> authenticated(message);
            case "LOBBY_LIST" -> showLobbies(message.data().getOrDefault("lobbies", ""));
            case "JOINED" -> joined(message.data().getOrDefault("lobby", ""));
            case "MESSAGE" -> appendChatMessage(message);
            case "ERROR" -> status("Ошибка [" + message.data().getOrDefault("code", "")
                    + "]: " + message.data().getOrDefault("message", "Неизвестная ошибка"));
            case "SENT", "PONG", "LEFT", "BYE" -> LOGGER.debug(
                    "Получен ответ {}", message.type());
            default -> status("Получен неизвестный ответ: " + message.type());
        }
    }

    /**
     * Завершает переход в состояние аутентифицированного клиента.
     *
     * @param message ответ AUTH_OK
     */
    private void authenticated(ProtocolMessage message) {
        String name = message.data().getOrDefault("username", "");
        status("Выполнен вход: " + name);
        updateState(true, true);
        runNetworkAction(client::requestLobbies);
    }

    /**
     * Разбирает строковый список лобби.
     *
     * @param encoded строки вида id=title
     */
    private void showLobbies(String encoded) {
        List<LobbyItem> items = Arrays.stream(encoded.split("\\R"))
                .filter(line -> !line.isBlank() && line.contains("="))
                .map(line -> line.split("=", 2))
                .map(parts -> new LobbyItem(parts[0], parts[1]))
                .toList();
        lobbyBox.getItems().setAll(items);
        status("Получено доступных лобби: " + items.size());
    }

    /**
     * Обновляет выбранное лобби.
     *
     * @param lobbyId идентификатор
     */
    private void joined(String lobbyId) {
        currentLobby = lobbyId;
        historyArea.clear();
        status("Вход в лобби: " + lobbyId);
        sendButton.setDisable(false);
        messageField.setDisable(false);
    }

    /**
     * Добавляет доставленное сообщение в историю текущего сеанса.
     *
     * @param message событие MESSAGE
     */
    private void appendChatMessage(ProtocolMessage message) {
        if (!currentLobby.equals(message.data().getOrDefault("lobby", ""))) {
            LOGGER.warn("Клиент отбросил событие неактивного лобби");
            return;
        }
        String timestamp = message.data().getOrDefault("timestamp", Instant.now().toString());
        String time;
        try {
            time = TIME_FORMAT.format(Instant.parse(timestamp));
        } catch (RuntimeException exception) {
            time = "--:--:--";
        }
        historyArea.appendText(String.format("[%s] %s: %s%n", time,
                message.data().getOrDefault("author", "?"),
                message.data().getOrDefault("text", "")));
    }

    /**
     * Обрабатывает потерю соединения в потоке JavaFX.
     *
     * @param message причина
     */
    @Override
    public void onDisconnected(String message) {
        Platform.runLater(() -> {
            currentLobby = "";
            status(message);
            updateState(false, false);
        });
    }

    /**
     * Включает элементы согласно состоянию соединения и входа.
     *
     * @param connected наличие соединения
     * @param authenticated успешный вход
     */
    private void updateState(boolean connected, boolean authenticated) {
        hostField.setDisable(connected);
        portField.setDisable(connected);
        connectButton.setDisable(connected);
        usernameField.setDisable(!connected || authenticated);
        passwordField.setDisable(!connected || authenticated);
        registerButton.setDisable(!connected || authenticated);
        loginButton.setDisable(!connected || authenticated);
        lobbyBox.setDisable(!authenticated);
        manualLobbyField.setDisable(!authenticated);
        joinButton.setDisable(!authenticated);
        messageField.setDisable(!authenticated || currentLobby.isEmpty());
        sendButton.setDisable(!authenticated || currentLobby.isEmpty());
    }

    /**
     * Показывает ошибку из любого потока.
     *
     * @param message текст
     */
    private void showLocalError(String message) {
        Platform.runLater(() -> {
            status(message);
            if (client == null || !client.isConnected()) {
                updateState(false, false);
            }
        });
    }

    /**
     * Меняет строку состояния.
     *
     * @param message текст состояния
     */
    private void status(String message) {
        statusLabel.setText(message);
    }

    /** Закрывает сетевой клиент при выходе из JavaFX. */
    @Override
    public void stop() {
        if (client != null) {
            client.close();
        }
    }

    /** Сетевое действие, которое может завершиться ожидаемой ошибкой. */
    @FunctionalInterface
    private interface NetworkAction {
        /**
         * Выполняет действие.
         *
         * @throws IOException при сетевой ошибке
         * @throws ProtocolException при ошибке протокола
         */
        void run() throws IOException, ProtocolException;
    }
}

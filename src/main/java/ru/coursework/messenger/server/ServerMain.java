package ru.coursework.messenger.server;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.coursework.messenger.common.ValidationException;

import java.io.IOException;
import java.net.BindException;
import java.nio.file.Path;

/** Консольная точка входа сервера. */
public final class ServerMain {
    /** Закрывает возможность создания экземпляра точки входа. */
    private ServerMain() {
    }

    /**
     * Загружает конфигурацию и запускает сервер.
     *
     * @param args параметры: {@code --config}, {@code --host}, {@code --port}
     */
    public static void main(String[] args) {
        System.setProperty("logFile", System.getProperty("logFile", "logs/server.log"));
        Logger logger = LogManager.getLogger(ServerMain.class);
        try {
            Arguments arguments = Arguments.parse(args);
            ServerConfig config = ServerConfig.load(
                    arguments.config(), arguments.host(), arguments.port());
            try (MessengerServer server = new MessengerServer(config)) {
                Runtime.getRuntime().addShutdownHook(new Thread(server::stop, "server-shutdown"));
                server.start();
            }
        } catch (BindException exception) {
            logger.error("Не удалось запустить сервер: адрес или порт уже занят ({})",
                    exception.getMessage());
            System.exit(2);
        } catch (ValidationException | IllegalArgumentException exception) {
            logger.error("Некорректная конфигурация сервера: {}", exception.getMessage());
            System.exit(2);
        } catch (IOException exception) {
            logger.error("Сервер завершён из-за ошибки ввода-вывода: {}", exception.getMessage());
            System.exit(3);
        }
    }

    /** Разобранные аргументы командной строки. */
    private record Arguments(Path config, String host, Integer port) {
        /**
         * Создаёт набор аргументов.
         *
         * @param config файл конфигурации
         * @param host адрес или {@code null}
         * @param port порт или {@code null}
         */
        private Arguments {
        }

        /**
         * Разбирает именованные пары аргументов.
         *
         * @param args исходные аргументы
         * @return разобранные значения
         */
        private static Arguments parse(String[] args) {
            Path config = Path.of("config", "server.properties");
            String host = null;
            Integer port = null;
            for (int index = 0; index < args.length; index += 2) {
                if (index + 1 >= args.length) {
                    throw new IllegalArgumentException("После " + args[index] + " требуется значение");
                }
                switch (args[index]) {
                    case "--config" -> config = Path.of(args[index + 1]);
                    case "--host" -> host = args[index + 1];
                    case "--port" -> port = Integer.valueOf(args[index + 1]);
                    default -> throw new IllegalArgumentException(
                            "Неизвестный параметр: " + args[index]);
                }
            }
            return new Arguments(config, host, port);
        }
    }
}

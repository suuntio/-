package ru.coursework.messenger.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.coursework.messenger.client.ClientConfig;
import ru.coursework.messenger.common.ValidationException;

/** Проверяет загрузку конфигурации, включая текст UTF-8. */
final class ServerConfigTest {
    @Test
    void reportsInvalidClientSettings(@TempDir Path tempDir) throws Exception {
        Path file = tempDir.resolve("server.properties");
        Files.writeString(file, "client.host=\\uXYZ0");

        assertThrows(ValidationException.class, () -> ClientConfig.load(file));
    }

    /** Проверяет UTF-8 и согласованные серверные и клиентские настройки. */
    @Test
    void loadsCyrillicLobbyTitleAndClientDefaultsAsUtf8() throws Exception {
        Path file = Files.createTempFile("messenger-config-", ".properties");
        try {
            Files.writeString(file, """
                    server.host=127.0.0.1
                    server.port=4444
                    server.maxMessageChars=1200
                    client.host=192.168.1.25
                    lobby.general.title=Общее лобби
                    lobby.general.members=*
                    """, StandardCharsets.UTF_8);

            ServerConfig config = ServerConfig.load(file, null, null);
            ClientConfig clientConfig = ClientConfig.load(file);

            assertEquals("Общее лобби", config.lobbies().get("general").title());
            assertEquals("192.168.1.25", clientConfig.host());
            assertEquals(4444, clientConfig.port());
            assertEquals(1200, clientConfig.maxMessageChars());

            Files.writeString(file, """
                    server.host=0.0.0.0
                    server.port=4445
                    server.maxMessageChars=500
                    lobby.general.title=Общее лобби
                    lobby.general.members=*
                    """, StandardCharsets.UTF_8);
            ClientConfig localhostConfig = ClientConfig.load(file);
            assertEquals("127.0.0.1", localhostConfig.host());
            assertEquals(4445, localhostConfig.port());
        } finally {
            Files.deleteIfExists(file);
        }
    }
}

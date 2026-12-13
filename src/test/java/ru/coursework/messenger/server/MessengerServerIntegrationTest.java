package ru.coursework.messenger.server;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.coursework.messenger.common.MessageCodec;
import ru.coursework.messenger.common.ProtocolMessage;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.time.Duration;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MessengerServerIntegrationTest {
    private MessengerServer server;
    private Thread serverThread;

    @BeforeEach
    void startServer() throws Exception {
        ServerConfig config = new ServerConfig(
                "127.0.0.1", 0, 65_536, 500, Map.of(
                "general", new LobbyDefinition("general", "Общее", Set.of("*")),
                "secret", new LobbyDefinition("secret", "Секрет", Set.of("alice"))));
        server = new MessengerServer(config);
        serverThread = new Thread(() -> {
            try {
                server.start();
            } catch (Exception exception) {
                if (server.isRunning()) {
                    throw new RuntimeException(exception);
                }
            }
        }, "integration-server");
        serverThread.start();
        long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while ((!server.isRunning() || server.localPort() <= 0) && System.nanoTime() < deadline) {
            Thread.onSpinWait();
        }
        assertTrue(server.isRunning());
        assertTrue(server.localPort() > 0);
    }

    @AfterEach
    void stopServer() throws Exception {
        server.stop();
        serverThread.join(2_000);
    }

    @Test
    void exchangesMessagesAndEnforcesAccessAndAuthorIdentity() throws Exception {
        try (Peer alice = new Peer(server.localPort());
             Peer bob = new Peer(server.localPort());
             Peer observer = new Peer(server.localPort());
             Peer duplicatePeer = new Peer(server.localPort())) {
            assertEquals("AUTH_OK", alice.request("REGISTER",
                    Map.of("username", "alice", "password", "secret1")).type());
            assertEquals("AUTH_OK", bob.request("REGISTER",
                    Map.of("username", "bob", "password", "secret2")).type());
            assertEquals("AUTH_OK", observer.request("REGISTER",
                    Map.of("username", "carol", "password", "secret3")).type());

            ProtocolMessage duplicate = duplicatePeer.request("REGISTER",
                    Map.of("username", "alice", "password", "secret4"));
            assertEquals("ERROR", duplicate.type());
            assertEquals("REGISTRATION_FAILED", duplicate.data().get("code"));

            assertEquals("JOINED", alice.request("JOIN_LOBBY", Map.of("lobby", "general")).type());
            assertEquals("JOINED", bob.request("JOIN_LOBBY", Map.of("lobby", "general")).type());
            ProtocolMessage denied = observer.request("JOIN_LOBBY", Map.of("lobby", "secret"));
            assertEquals("ERROR", denied.type());
            assertEquals("ACCESS_DENIED", denied.data().get("code"));

            assertEquals("JOINED", alice.request("JOIN_LOBBY", Map.of("lobby", "secret")).type());
            alice.send("SEND_MESSAGE", Map.of("lobby", "secret", "text", "Закрытое сообщение"));
            ProtocolMessage privateMessage = alice.read();
            assertEquals("MESSAGE", privateMessage.type());
            assertEquals("secret", privateMessage.data().get("lobby"));
            assertEquals("SENT", alice.read().type());
            observer.assertNoMessageAndStillConnected();

            assertEquals("JOINED", alice.request("JOIN_LOBBY", Map.of("lobby", "general")).type());
            alice.send("SEND_MESSAGE", Map.of("lobby", "general", "text", "Привет, Bob"));
            assertEquals("MESSAGE", alice.read().type());
            ProtocolMessage received = bob.read();
            assertEquals("MESSAGE", received.type());
            assertEquals("alice", received.data().get("author"));
            assertEquals("Привет, Bob", received.data().get("text"));
            assertEquals("SENT", alice.read().type());

            bob.send("SEND_MESSAGE", Map.of(
                    "lobby", "general", "text", "Подмена", "author", "alice"));
            ProtocolMessage spoofing = bob.read();
            assertEquals("ERROR", spoofing.type());
            assertEquals("AUTHOR_FORBIDDEN", spoofing.data().get("code"));

            observer.assertNoMessageAndStillConnected();
        }
    }

    private static final class Peer implements AutoCloseable {
        private final Socket socket;
        private final DataInputStream input;
        private final DataOutputStream output;
        private final MessageCodec codec = new MessageCodec(65_536);

        private Peer(int port) throws Exception {
            socket = new Socket("127.0.0.1", port);
            socket.setSoTimeout(2_000);
            input = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
            output = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
        }

        private ProtocolMessage request(String type, Map<String, String> data) throws Exception {
            send(type, data);
            return read();
        }

        private void send(String type, Map<String, String> data) throws Exception {
            codec.write(output, ProtocolMessage.request(type, data));
        }

        private ProtocolMessage read() throws Exception {
            return codec.read(input);
        }

        private void assertNoMessageAndStillConnected() throws Exception {
            int previousTimeout = socket.getSoTimeout();
            socket.setSoTimeout(250);
            try {
                assertThrows(SocketTimeoutException.class, this::read);
            } finally {
                socket.setSoTimeout(previousTimeout);
            }
            assertEquals("PONG", request("PING", Map.of()).type());
        }

        @Override
        public void close() throws java.io.IOException {
            socket.close();
        }
    }
}

package ru.coursework.messenger.client;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import ru.coursework.messenger.common.MessageCodec;
import ru.coursework.messenger.common.ProtocolMessage;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MessengerClientTest {
    @ParameterizedTest
    @ValueSource(strings = {"matching", "unmatched", "closed"})
    void requiresMatchingPongBeforeReportingConnected(String responseMode) throws Exception {
        CompletableFuture<Void> peer;
        try (ServerSocket listener = new ServerSocket();
             MessengerClient client = new MessengerClient(new ClientListener() {
                 @Override
                 public void onMessage(ProtocolMessage message) {
                 }

                 @Override
                 public void onDisconnected(String message) {
                 }
             })) {
            listener.bind(new InetSocketAddress("127.0.0.1", 0));
            listener.setSoTimeout(2_000);
            peer = CompletableFuture.runAsync(() -> {
                try (var socket = listener.accept()) {
                    socket.setSoTimeout(2_000);
                    var input = new DataInputStream(socket.getInputStream());
                    var output = new DataOutputStream(socket.getOutputStream());
                    var codec = new MessageCodec(65_536);
                    ProtocolMessage ping = codec.read(input);
                    assertEquals("PING", ping.type());
                    assertFalse(client.isConnected());
                    if ("matching".equals(responseMode)) {
                        codec.write(output, ProtocolMessage.response(ping, "PONG", Map.of()));
                        assertEquals("DISCONNECT", codec.read(input).type());
                    } else if ("unmatched".equals(responseMode)) {
                        codec.write(output, ProtocolMessage.request("PONG", Map.of()));
                    }
                } catch (Exception exception) {
                    throw new CompletionException(exception);
                }
            });
            if ("matching".equals(responseMode)) {
                client.connect("127.0.0.1", listener.getLocalPort());
                assertTrue(client.isConnected());
            } else {
                assertTimeout(Duration.ofSeconds(6), () -> assertThrows(IOException.class,
                        () -> client.connect("127.0.0.1", listener.getLocalPort())));
                assertFalse(client.isConnected());
            }
        }
        peer.get(3, TimeUnit.SECONDS);
    }
}

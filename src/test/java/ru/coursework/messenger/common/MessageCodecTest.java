package ru.coursework.messenger.common;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MessageCodecTest {
    @Test
    void readsTwoConsecutiveFrames() throws Exception {
        MessageCodec codec = new MessageCodec(4096);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream output = new DataOutputStream(bytes);
        codec.write(output, new ProtocolMessage("ONE", "1", Map.of("value", "a")));
        codec.write(output, new ProtocolMessage("TWO", "2", Map.of("value", "b")));
        DataInputStream input = new DataInputStream(new ByteArrayInputStream(bytes.toByteArray()));
        assertEquals("ONE", codec.read(input).type());
        assertEquals("TWO", codec.read(input).type());
    }

    @Test
    void assemblesFrameFromSmallInputChunks() throws Exception {
        MessageCodec codec = new MessageCodec(4096);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        codec.write(new DataOutputStream(bytes),
                new ProtocolMessage("CHUNKED", "1", Map.of("text", "данные")));
        InputStream chunks = new ChunkedInputStream(bytes.toByteArray(), 2);
        assertEquals("CHUNKED", codec.read(new DataInputStream(chunks)).type());
    }

    @Test
    void rejectsMalformedJsonAndInvalidLength() {
        MessageCodec codec = new MessageCodec(4096);
        assertThrows(ProtocolException.class, () -> codec.fromJson("not-json"));
        byte[] invalidLength = {0, 0, 0, 0};
        assertThrows(ProtocolException.class,
                () -> codec.read(new DataInputStream(new ByteArrayInputStream(invalidLength))));
    }

    private static final class ChunkedInputStream extends InputStream {
        private final ByteArrayInputStream delegate;
        private final int chunkSize;

        private ChunkedInputStream(byte[] bytes, int chunkSize) {
            delegate = new ByteArrayInputStream(bytes);
            this.chunkSize = chunkSize;
        }

        @Override
        public int read() {
            return delegate.read();
        }

        @Override
        public int read(byte[] buffer, int offset, int length) {
            return delegate.read(buffer, offset, Math.min(length, chunkSize));
        }
    }
}

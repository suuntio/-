package ru.coursework.messenger.common;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Кодирует JSON-сообщения в TCP-кадры с четырёхбайтовой длиной. */
public final class MessageCodec {
    private final Gson gson;
    private final int maxFrameBytes;

    /**
     * Задаёт предельный размер тела кадра.
     *
     * @param maxFrameBytes максимальная длина JSON-кадра в байтах
     */
    public MessageCodec(int maxFrameBytes) {
        if (maxFrameBytes < 128) {
            throw new IllegalArgumentException("Лимит кадра должен быть не меньше 128 байт");
        }
        this.gson = new Gson();
        this.maxFrameBytes = maxFrameBytes;
    }

    /**
     * Считывает тело кадра целиком, в том числе при нескольких чтениях из TCP.
     *
     * @param input входной поток
     * @return разобранное сообщение
     * @throws IOException при сетевой ошибке или конце потока
     * @throws ProtocolException при неверной длине или JSON
     */
    public ProtocolMessage read(DataInputStream input) throws IOException, ProtocolException {
        int length = input.readInt();
        if (length <= 0 || length > maxFrameBytes) {
            throw new ProtocolException("Недопустимая длина кадра: " + length);
        }
        byte[] payload = input.readNBytes(length);
        if (payload.length != length) {
            throw new EOFException("Соединение закрыто внутри кадра");
        }
        return fromJson(new String(payload, StandardCharsets.UTF_8));
    }

    /**
     * Записывает один кадр и сбрасывает буфер выходного потока.
     *
     * @param output выходной поток
     * @param message сообщение
     * @throws IOException при ошибке записи
     * @throws ProtocolException если кадр превышает лимит
     */
    public void write(DataOutputStream output, ProtocolMessage message)
            throws IOException, ProtocolException {
        byte[] payload = toJson(message).getBytes(StandardCharsets.UTF_8);
        if (payload.length > maxFrameBytes) {
            throw new ProtocolException("Сообщение превышает лимит сетевого кадра");
        }
        output.writeInt(payload.length);
        output.write(payload);
        output.flush();
    }

    /**
     * Преобразует сообщение в JSON.
     *
     * @param message сообщение протокола
     * @return JSON-строка
     */
    public String toJson(ProtocolMessage message) {
        return gson.toJson(message);
    }

    /**
     * Разбирает JSON и проверяет базовые поля.
     *
     * @param json JSON-строка
     * @return сообщение протокола
     * @throws ProtocolException если JSON некорректен
     */
    public ProtocolMessage fromJson(String json) throws ProtocolException {
        try {
            ProtocolMessage message = gson.fromJson(json, ProtocolMessage.class);
            if (message == null || message.type() == null || message.type().isBlank()) {
                throw new ProtocolException("В сообщении отсутствует тип");
            }
            return new ProtocolMessage(message.type(), message.requestId(), message.data());
        } catch (JsonParseException | NullPointerException exception) {
            throw new ProtocolException("Некорректный JSON", exception);
        }
    }
}

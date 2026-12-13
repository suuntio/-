package ru.coursework.messenger.common;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Сообщение прикладного протокола между клиентом и сервером. */
public final class ProtocolMessage {
    private final String type;
    private final String requestId;
    private final Map<String, String> data;

    /**
     * Создаёт сообщение протокола.
     *
     * @param type тип команды или события
     * @param requestId идентификатор запроса
     * @param data строковые поля сообщения
     */
    public ProtocolMessage(String type, String requestId, Map<String, String> data) {
        this.type = Objects.requireNonNull(type, "type");
        this.requestId = requestId == null ? "" : requestId;
        this.data = Collections.unmodifiableMap(new HashMap<>(data == null ? Map.of() : data));
    }

    /**
     * Создаёт клиентский запрос с новым идентификатором.
     *
     * @param type тип запроса
     * @param data поля запроса
     * @return новый запрос
     */
    public static ProtocolMessage request(String type, Map<String, String> data) {
        return new ProtocolMessage(type, UUID.randomUUID().toString(), data);
    }

    /**
     * Создаёт ответ на запрос.
     *
     * @param request исходный запрос
     * @param type тип ответа
     * @param data поля ответа
     * @return сообщение-ответ
     */
    public static ProtocolMessage response(
            ProtocolMessage request, String type, Map<String, String> data) {
        return new ProtocolMessage(type, request.requestId(), data);
    }

    /** @return тип сообщения */
    public String type() {
        return type;
    }

    /** @return идентификатор запроса */
    public String requestId() {
        return requestId;
    }

    /** @return неизменяемая карта полей */
    public Map<String, String> data() {
        return data;
    }

    /**
     * Возвращает обязательное поле.
     *
     * @param name имя поля
     * @return значение поля
     * @throws ProtocolException если поле отсутствует
     */
    public String required(String name) throws ProtocolException {
        String value = data.get(name);
        if (value == null) {
            throw new ProtocolException("Отсутствует обязательное поле: " + name);
        }
        return value;
    }
}

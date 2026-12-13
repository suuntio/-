package ru.coursework.messenger.client;

import ru.coursework.messenger.common.ProtocolMessage;

/** Получает события сетевого клиента независимо от JavaFX. */
public interface ClientListener {
    /**
     * Вызывается для каждого принятого сообщения протокола.
     *
     * @param message сообщение сервера
     */
    void onMessage(ProtocolMessage message);

    /**
     * Вызывается при потере соединения или ошибке чтения.
     *
     * @param message понятное описание
     */
    void onDisconnected(String message);
}

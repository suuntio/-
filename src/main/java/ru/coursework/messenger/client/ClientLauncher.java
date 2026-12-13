package ru.coursework.messenger.client;

import javafx.application.Application;

/** Не наследующая JavaFX точка входа исполняемого JAR. */
public final class ClientLauncher {
    /** Закрывает возможность создания экземпляра. */
    private ClientLauncher() {
    }

    /**
     * Настраивает журнал и запускает JavaFX.
     *
     * @param args параметры JavaFX
     */
    public static void main(String[] args) {
        System.setProperty("logFile", System.getProperty("logFile", "logs/client.log"));
        Application.launch(MessengerClientApplication.class, args);
    }
}

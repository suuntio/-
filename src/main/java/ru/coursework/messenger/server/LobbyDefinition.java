package ru.coursework.messenger.server;

import java.util.Set;
import java.util.stream.Collectors;

/** Описание лобби и списка пользователей, которым разрешён доступ. */
public record LobbyDefinition(String id, String title, Set<String> allowedUsers) {
    /**
     * Сохраняет список доступа с тем же правилом регистра, что и реестр.
     *
     * @param id машинный идентификатор
     * @param title отображаемое название
     * @param allowedUsers допустимые имена или символ {@code *}
     */
    public LobbyDefinition {
        allowedUsers = allowedUsers.stream()
                .map(UserRegistry::accountKey)
                .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Проверяет доступ пользователя.
     *
     * @param username имя пользователя
     * @return {@code true}, если доступ разрешён
     */
    public boolean allows(String username) {
        return allowedUsers.contains("*") || allowedUsers.contains(UserRegistry.accountKey(username));
    }
}

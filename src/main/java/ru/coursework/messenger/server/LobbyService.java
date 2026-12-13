package ru.coursework.messenger.server;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Выполняет поиск лобби и серверную проверку прав доступа. */
public final class LobbyService {
    private final Map<String, LobbyDefinition> lobbies;

    /**
     * Создаёт сервис лобби.
     *
     * @param lobbies конфигурация лобби
     */
    public LobbyService(Map<String, LobbyDefinition> lobbies) {
        this.lobbies = Map.copyOf(lobbies);
    }

    /**
     * Возвращает только разрешённые пользователю лобби с помощью Stream API.
     *
     * @param username имя пользователя
     * @return отсортированный список
     */
    public List<LobbyDefinition> availableFor(String username) {
        return lobbies.values().stream()
                .filter(lobby -> lobby.allows(username))
                .sorted(Comparator.comparing(LobbyDefinition::id))
                .toList();
    }

    /**
     * Ищет лобби по идентификатору.
     *
     * @param lobbyId идентификатор
     * @return найденное лобби
     */
    public Optional<LobbyDefinition> find(String lobbyId) {
        return Optional.ofNullable(lobbies.get(lobbyId));
    }

    /**
     * Проверяет доступ с учётом существования лобби.
     *
     * @param lobbyId идентификатор лобби
     * @param username имя пользователя
     * @return {@code true}, если лобби существует и разрешено
     */
    public boolean canAccess(String lobbyId, String username) {
        return find(lobbyId).map(lobby -> lobby.allows(username)).orElse(false);
    }
}

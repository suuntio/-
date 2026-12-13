package ru.coursework.messenger.server;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LobbyServiceTest {
    @Test
    void filtersLobbiesByServerSidePermissions() {
        LobbyService service = new LobbyService(Map.of(
                "general", new LobbyDefinition("general", "Общее", Set.of("*")),
                "secret", new LobbyDefinition("secret", "Секрет", Set.of("alice"))));
        assertEquals(2, service.availableFor("alice").size());
        assertEquals(1, service.availableFor("bob").size());
        assertTrue(service.canAccess("secret", "alice"));
        assertTrue(service.canAccess("secret", "Alice"));
        assertEquals(2, service.availableFor("ALICE").size());
        assertFalse(service.canAccess("secret", "bob"));
        assertFalse(service.canAccess("missing", "alice"));
    }
}

package ru.coursework.messenger.server;

import org.junit.jupiter.api.Test;
import ru.coursework.messenger.common.ValidationException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserRegistryTest {
    @Test
    void registersAndAuthenticatesUser() throws ValidationException {
        UserRegistry registry = new UserRegistry();
        assertEquals("alice", registry.register("alice", "secret1".toCharArray()));
        assertTrue(registry.contains("ALICE"));
        assertEquals("alice", registry.authenticate("Alice", "secret1".toCharArray()));
    }

    @Test
    void rejectsDuplicateNameIgnoringCase() throws ValidationException {
        UserRegistry registry = new UserRegistry();
        registry.register("alice", "secret1".toCharArray());
        assertThrows(ValidationException.class,
                () -> registry.register("ALICE", "secret2".toCharArray()));
    }

    @Test
    void rejectsWrongPassword() throws ValidationException {
        UserRegistry registry = new UserRegistry();
        registry.register("alice", "secret1".toCharArray());
        assertThrows(ValidationException.class,
                () -> registry.authenticate("alice", "wrong99".toCharArray()));
    }
}

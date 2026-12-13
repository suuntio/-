package ru.coursework.messenger.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InputValidatorTest {
    @Test
    void acceptsValidMessageAndTrimsEdges() throws ValidationException {
        assertEquals("Привет", InputValidator.validateMessage("  Привет  ", 20));
    }

    @Test
    void rejectsEmptyAndOversizedMessages() {
        assertThrows(ValidationException.class,
                () -> InputValidator.validateMessage("   ", 20));
        assertThrows(ValidationException.class,
                () -> InputValidator.validateMessage("123456", 5));
    }

    @Test
    void validatesUsernameAndPassword() {
        assertThrows(ValidationException.class, () -> InputValidator.validateUsername(""));
        assertThrows(ValidationException.class, () -> InputValidator.validateUsername("a b"));
        assertThrows(ValidationException.class, () -> InputValidator.validatePassword("123"));
    }
}

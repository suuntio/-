package ru.coursework.messenger.client;

/** Элемент списка доступных лобби. */
public record LobbyItem(String id, String title) {
    /**
     * Создаёт элемент лобби.
     *
     * @param id идентификатор
     * @param title название
     */
    public LobbyItem {
    }

    /** @return название для ComboBox */
    @Override
    public String toString() {
        return title + " (" + id + ")";
    }
}

package ru.coursework.messenger.server;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;

/** Формирует и проверяет PBKDF2-хеши паролей. */
public final class PasswordHasher {
    private static final int ITERATIONS = 120_000;
    private static final int KEY_LENGTH = 256;
    private static final int SALT_LENGTH = 16;
    private final SecureRandom secureRandom;

    /** Создаёт хешер с криптографическим генератором случайных чисел. */
    public PasswordHasher() {
        secureRandom = new SecureRandom();
    }

    /**
     * Создаёт соль и хеш пароля.
     *
     * @param password пароль в памяти вызывающего кода
     * @return запись с солью и хешем
     * @throws GeneralSecurityException если алгоритм недоступен
     */
    public PasswordRecord hash(char[] password) throws GeneralSecurityException {
        byte[] salt = new byte[SALT_LENGTH];
        secureRandom.nextBytes(salt);
        return new PasswordRecord(salt, derive(password, salt));
    }

    /**
     * Проверяет пароль без сравнения строк открытого текста.
     *
     * @param password введённый пароль
     * @param record сохранённая соль и хеш
     * @return {@code true} при совпадении
     * @throws GeneralSecurityException если алгоритм недоступен
     */
    public boolean matches(char[] password, PasswordRecord record)
            throws GeneralSecurityException {
        return MessageDigest.isEqual(record.hash(), derive(password, record.salt()));
    }

    /**
     * Вычисляет PBKDF2-HMAC-SHA256.
     *
     * @param password пароль
     * @param salt соль
     * @return производный ключ
     * @throws GeneralSecurityException если алгоритм недоступен
     */
    private byte[] derive(char[] password, byte[] salt) throws GeneralSecurityException {
        PBEKeySpec specification = new PBEKeySpec(password, salt, ITERATIONS, KEY_LENGTH);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(specification)
                    .getEncoded();
        } finally {
            specification.clearPassword();
        }
    }

    /** Неизменяемая запись соли и хеша. */
    public record PasswordRecord(byte[] salt, byte[] hash) {
        /**
         * Создаёт защищённые копии массивов.
         *
         * @param salt соль
         * @param hash хеш
         */
        public PasswordRecord {
            salt = salt.clone();
            hash = hash.clone();
        }

        /** @return копия соли */
        @Override
        public byte[] salt() {
            return salt.clone();
        }

        /** @return копия хеша */
        @Override
        public byte[] hash() {
            return hash.clone();
        }
    }
}

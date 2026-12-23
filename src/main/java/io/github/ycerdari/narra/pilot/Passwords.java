package io.github.ycerdari.narra.pilot;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;

final class Passwords {
    private static final SecureRandom RANDOM = new SecureRandom();
    static final int ROUNDS = 600_000;
    private Passwords() {}

    static byte[] salt() {
        byte[] bytes = new byte[16];
        RANDOM.nextBytes(bytes);
        return bytes;
    }

    static byte[] create(String password, byte[] salt) {
        if (password == null || password.strip().length() < 15 || password.length() > 256)
            throw new IllegalArgumentException("Use a passphrase of 15 to 256 characters.");
        return derive(password, salt, ROUNDS);
    }

    static boolean matches(String password, byte[] salt, int rounds, byte[] stored) {
        if (password == null || password.length() > 256) return false;
        return MessageDigest.isEqual(derive(password, salt, rounds), stored);
    }

    private static byte[] derive(String password, byte[] salt, int rounds) {
        char[] chars = password.toCharArray();
        var spec = new PBEKeySpec(chars, salt, rounds, 256);
        Arrays.fill(chars, '\0');
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Password processing is unavailable.", ex);
        } finally {
            spec.clearPassword();
        }
    }
}

package ru.promo.shortener.infra.generator;

import ru.promo.shortener.core.service.ShortCodeGenerator;

import java.security.SecureRandom;

public final class RandomBase62ShortCodeGenerator implements ShortCodeGenerator {
    private static final char[] ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz".toCharArray();
    private final SecureRandom random = new SecureRandom();

    @Override
    public String generate(int length) {
        if (length < 4) {
            throw new IllegalArgumentException("length must be >= 4");
        }
        char[] buf = new char[length];
        for (int i = 0; i < length; i++) {
            buf[i] = ALPHABET[random.nextInt(ALPHABET.length)];
        }
        return new String(buf);
    }
}

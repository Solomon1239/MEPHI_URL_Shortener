package ru.promo.shortener.core.service;

public interface ShortCodeGenerator {
    /**
     * Generate a short code (without baseUrl).
     */
    String generate(int length);
}

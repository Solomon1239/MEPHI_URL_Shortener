package ru.promo.shortener.core.service;

import java.net.URI;

public final class ShortUrlParser {
    private final String baseUrl;

    public ShortUrlParser(String baseUrl) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl : baseUrl + "/";
    }

    /**
     * Accepts:
     * - plain code: Ab12CdE
     * - full short url: http://clck.ru/Ab12CdE
     */
    public String extractCode(String codeOrShortUrl) {
        if (codeOrShortUrl == null || codeOrShortUrl.isBlank()) {
            throw new IllegalArgumentException("Short code is empty");
        }
        String s = codeOrShortUrl.trim();

        // If user typed full URL, parse it
        if (s.startsWith("http://") || s.startsWith("https://")) {
            URI uri = URI.create(s);
            String path = uri.getPath();
            if (path == null) {
                throw new IllegalArgumentException("Invalid short URL: " + s);
            }
            String code = path.startsWith("/") ? path.substring(1) : path;
            if (code.isBlank()) {
                throw new IllegalArgumentException("Invalid short URL: " + s);
            }
            return code;
        }

        // Otherwise assume it is code
        return s;
    }

    public String toShortUrl(String code) {
        return baseUrl + code;
    }
}

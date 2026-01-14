package ru.promo.shortener.core.service;

import java.net.IDN;
import java.net.URI;
import java.net.URISyntaxException;

public final class UrlValidator {

    public String validateAndNormalize(String url) {
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("URL is empty");
        }
        String trimmed = url.trim();

        URI uri;
        try {
            uri = new URI(trimmed);
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("Invalid URL syntax: " + trimmed);
        }

        String scheme = uri.getScheme();
        if (scheme == null || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))) {
            throw new IllegalArgumentException("Only http/https URLs are supported");
        }

        String host = uri.getHost();
        // URI.getHost() can be null for some inputs like "http://localhost:8080" -> host exists, ok.
        // But for "http://example.com" -> host exists, ok.
        // For "http://127.0.0.1" -> host exists, ok.
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("URL must contain a host (domain), example: https://example.com/page");
        }

        // Normalize international domains
        String asciiHost = IDN.toASCII(host);

        // Rebuild normalized URI
        try {
            URI normalized = new URI(
                    uri.getScheme().toLowerCase(),
                    uri.getUserInfo(),
                    asciiHost,
                    uri.getPort(),
                    uri.getPath(),
                    uri.getQuery(),
                    uri.getFragment()
            );

            return normalized.toString();
        } catch (URISyntaxException e) {
            // Shouldn't happen often, but if it happens — treat as invalid input.
            throw new IllegalArgumentException("Cannot normalize URL: " + trimmed);
        }
    }
}

package ru.promo.shortener.core.service;

public final class OpenResult {
    private final boolean opened;
    private final String message;
    private final String originalUrl; // may be null

    private OpenResult(boolean opened, String message, String originalUrl) {
        this.opened = opened;
        this.message = message;
        this.originalUrl = originalUrl;
    }

    public static OpenResult ok(String originalUrl, String message) {
        return new OpenResult(true, message, originalUrl);
    }

    public static OpenResult failed(String message) {
        return new OpenResult(false, message, null);
    }

    public boolean isOpened() {
        return opened;
    }

    public String getMessage() {
        return message;
    }

    public String getOriginalUrl() {
        return originalUrl;
    }
}

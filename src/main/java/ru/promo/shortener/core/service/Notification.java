package ru.promo.shortener.core.service;

import java.time.Instant;
import java.util.Objects;

public final class Notification {
    private final NotificationType type;
    private final String code;
    private final String originalUrl;
    private final Instant happenedAt;
    private final String message;

    public Notification(NotificationType type, String code, String originalUrl, Instant happenedAt, String message) {
        this.type = Objects.requireNonNull(type);
        this.code = Objects.requireNonNull(code);
        this.originalUrl = Objects.requireNonNull(originalUrl);
        this.happenedAt = Objects.requireNonNull(happenedAt);
        this.message = Objects.requireNonNull(message);
    }

    public NotificationType getType() {
        return type;
    }

    public String getCode() {
        return code;
    }

    public String getOriginalUrl() {
        return originalUrl;
    }

    public Instant getHappenedAt() {
        return happenedAt;
    }

    public String getMessage() {
        return message;
    }

    @Override
    public String toString() {
        return "[" + happenedAt + "] " + message + " (code=" + code + ")";
    }
}

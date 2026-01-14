package ru.promo.shortener.core.repo;

public enum OpenAttemptStatus {
    SUCCESS,
    NOT_FOUND,
    EXPIRED_TTL,
    EXPIRED_CLICKS
}

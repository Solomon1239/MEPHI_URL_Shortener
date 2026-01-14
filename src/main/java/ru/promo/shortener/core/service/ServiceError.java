package ru.promo.shortener.core.service;

public final class ServiceError extends RuntimeException {
    public ServiceError(String message) {
        super(message);
    }
}

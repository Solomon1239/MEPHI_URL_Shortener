package ru.promo.shortener.infra.config;

import java.util.Objects;

public final class AppConfig {
    private final long ttlSeconds;
    private final long cleanupIntervalSeconds;
    private final String baseUrl;
    private final int codeLength;
    private final int defaultMaxClicks;
    private final int maxClicksUpperBound;
    private final String userIdFile;
    private final int notificationsMax;

    public AppConfig(long ttlSeconds,
                     long cleanupIntervalSeconds,
                     String baseUrl,
                     int codeLength,
                     int defaultMaxClicks,
                     int maxClicksUpperBound,
                     String userIdFile,
                     int notificationsMax) {
        this.ttlSeconds = ttlSeconds;
        this.cleanupIntervalSeconds = cleanupIntervalSeconds;
        this.baseUrl = Objects.requireNonNull(baseUrl);
        this.codeLength = codeLength;
        this.defaultMaxClicks = defaultMaxClicks;
        this.maxClicksUpperBound = maxClicksUpperBound;
        this.userIdFile = Objects.requireNonNull(userIdFile);
        this.notificationsMax = notificationsMax;
    }

    public long getTtlSeconds() {
        return ttlSeconds;
    }

    public long getCleanupIntervalSeconds() {
        return cleanupIntervalSeconds;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public int getCodeLength() {
        return codeLength;
    }

    public int getDefaultMaxClicks() {
        return defaultMaxClicks;
    }

    public int getMaxClicksUpperBound() {
        return maxClicksUpperBound;
    }

    public String getUserIdFile() {
        return userIdFile;
    }

    public int getNotificationsMax() {
        return notificationsMax;
    }
}

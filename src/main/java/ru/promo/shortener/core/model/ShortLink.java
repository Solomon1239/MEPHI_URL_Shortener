package ru.promo.shortener.core.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

public final class ShortLink {
    private final String code;
    private final String originalUrl;
    private final UUID ownerId;
    private final Instant createdAt;
    private final Instant expiresAt;
    private volatile int maxClicks;
    private final AtomicInteger clickCount = new AtomicInteger(0);
    private volatile LinkStatus status = LinkStatus.ACTIVE;

    public ShortLink(String code,
                     String originalUrl,
                     UUID ownerId,
                     Instant createdAt,
                     Instant expiresAt,
                     int maxClicks) {
        this.code = Objects.requireNonNull(code);
        this.originalUrl = Objects.requireNonNull(originalUrl);
        this.ownerId = Objects.requireNonNull(ownerId);
        this.createdAt = Objects.requireNonNull(createdAt);
        this.expiresAt = Objects.requireNonNull(expiresAt);
        this.maxClicks = maxClicks;
    }

    public String getCode() {
        return code;
    }

    public String getOriginalUrl() {
        return originalUrl;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public int getMaxClicks() {
        return maxClicks;
    }

    public int getClickCount() {
        return clickCount.get();
    }

    public LinkStatus getStatus() {
        return status;
    }

    public boolean isExpiredByTtl(Instant now) {
        return !now.isBefore(expiresAt);
    }

    public void mark(LinkStatus newStatus) {
        this.status = newStatus;
    }

    public void setMaxClicks(int maxClicks) {
        this.maxClicks = maxClicks;
    }

    /**
     * @return new click count after increment
     */
    public int incrementClickCount() {
        return clickCount.incrementAndGet();
    }

    @Override
    public String toString() {
        return "ShortLink{" +
                "code='" + code + '\'' +
                ", originalUrl='" + originalUrl + '\'' +
                ", ownerId=" + ownerId +
                ", createdAt=" + createdAt +
                ", expiresAt=" + expiresAt +
                ", maxClicks=" + maxClicks +
                ", clickCount=" + clickCount +
                ", status=" + status +
                '}';
    }
}

package ru.promo.shortener.core.repo;

import ru.promo.shortener.core.model.ShortLink;

import java.util.Optional;

public final class OpenAttemptResult {
    private final OpenAttemptStatus status;
    private final ShortLink link; // may be null
    private final boolean becameExpiredByClicks;

    private OpenAttemptResult(OpenAttemptStatus status, ShortLink link, boolean becameExpiredByClicks) {
        this.status = status;
        this.link = link;
        this.becameExpiredByClicks = becameExpiredByClicks;
    }

    public static OpenAttemptResult notFound() {
        return new OpenAttemptResult(OpenAttemptStatus.NOT_FOUND, null, false);
    }

    public static OpenAttemptResult expiredByTtl(ShortLink link) {
        return new OpenAttemptResult(OpenAttemptStatus.EXPIRED_TTL, link, false);
    }

    public static OpenAttemptResult expiredByClicks(ShortLink link) {
        return new OpenAttemptResult(OpenAttemptStatus.EXPIRED_CLICKS, link, false);
    }

    public static OpenAttemptResult success(ShortLink link, boolean becameExpiredByClicks) {
        return new OpenAttemptResult(OpenAttemptStatus.SUCCESS, link, becameExpiredByClicks);
    }

    public OpenAttemptStatus getStatus() {
        return status;
    }

    public Optional<ShortLink> getLink() {
        return Optional.ofNullable(link);
    }

    public boolean becameExpiredByClicks() {
        return becameExpiredByClicks;
    }
}

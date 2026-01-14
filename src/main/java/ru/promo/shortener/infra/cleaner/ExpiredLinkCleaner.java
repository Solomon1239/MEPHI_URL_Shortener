package ru.promo.shortener.infra.cleaner;

import ru.promo.shortener.core.model.ShortLink;
import ru.promo.shortener.core.repo.LinkRepository;
import ru.promo.shortener.core.service.Notification;
import ru.promo.shortener.core.service.NotificationCenter;
import ru.promo.shortener.core.service.NotificationType;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public final class ExpiredLinkCleaner implements AutoCloseable {

    private final LinkRepository repo;
    private final NotificationCenter notificationCenter;
    private final Clock clock;
    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "expired-link-cleaner");
        t.setDaemon(true);
        return t;
    });

    public ExpiredLinkCleaner(LinkRepository repo,
            NotificationCenter notificationCenter,
            Clock clock) {
        this.repo = Objects.requireNonNull(repo);
        this.notificationCenter = Objects.requireNonNull(notificationCenter);
        this.clock = Objects.requireNonNull(clock);
    }

    public void start(long intervalSeconds) {
        if (intervalSeconds < 1)
            throw new IllegalArgumentException("intervalSeconds must be >= 1");
        executor.scheduleAtFixedRate(this::runOnceSafely, intervalSeconds, intervalSeconds, TimeUnit.SECONDS);
    }

    private void runOnceSafely() {
        try {
            runOnce();
        } catch (Exception ignored) {

        }
    }

    public void runOnce() {
        Instant now = Instant.now(clock);
        List<ShortLink> removed = repo.deleteExpiredByTtl(now);
        for (ShortLink link : removed) {
            notificationCenter.add(link.getOwnerId(), new Notification(
                    NotificationType.EXPIRED_BY_TTL,
                    link.getCode(),
                    link.getOriginalUrl(),
                    now,
                    "Ссылка протухла по TTL и была удалена фоновым очистителем."));
        }
    }

    @Override
    public void close() {
        executor.shutdownNow();
    }
}

package ru.promo.shortener.core.service;

import ru.promo.shortener.core.model.ShortLink;
import ru.promo.shortener.core.repo.LinkRepository;
import ru.promo.shortener.core.repo.OpenAttemptResult;
import ru.promo.shortener.core.repo.OpenAttemptStatus;
import ru.promo.shortener.infra.browser.BrowserOpener;
import ru.promo.shortener.infra.repo.InMemoryLinkRepository;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class LinkServiceImpl implements LinkService {

    private final LinkRepository repo;
    private final ShortCodeGenerator generator;
    private final UrlValidator urlValidator;
    private final NotificationCenter notificationCenter;
    private final ShortUrlParser shortUrlParser;
    private final BrowserOpener browserOpener;
    private final Clock clock;

    private final int codeLength;
    private final long ttlSeconds;
    private final int defaultMaxClicks;
    private final int maxClicksUpperBound;

    public LinkServiceImpl(LinkRepository repo,
                           ShortCodeGenerator generator,
                           UrlValidator urlValidator,
                           NotificationCenter notificationCenter,
                           ShortUrlParser shortUrlParser,
                           BrowserOpener browserOpener,
                           Clock clock,
                           int codeLength,
                           long ttlSeconds,
                           int defaultMaxClicks,
                           int maxClicksUpperBound) {
        this.repo = repo;
        this.generator = generator;
        this.urlValidator = urlValidator;
        this.notificationCenter = notificationCenter;
        this.shortUrlParser = shortUrlParser;
        this.browserOpener = browserOpener;
        this.clock = clock;
        this.codeLength = codeLength;
        this.ttlSeconds = ttlSeconds;
        this.defaultMaxClicks = defaultMaxClicks;
        this.maxClicksUpperBound = maxClicksUpperBound;
    }

    @Override
    public ShortLink create(UUID userId, String originalUrl, Integer maxClicksOrNull) {
        String normalizedUrl = urlValidator.validateAndNormalize(originalUrl);

        int maxClicks = (maxClicksOrNull == null) ? defaultMaxClicks : maxClicksOrNull;
        validateMaxClicks(maxClicks);

        // Idempotency for the same user + url: return the same active link if exists
        return repo.findByOwnerAndUrl(userId, normalizedUrl).orElseGet(() -> {
            Instant now = Instant.now(clock);
            Instant expiresAt = now.plusSeconds(ttlSeconds);

            String code = generateUniqueCode();

            ShortLink link = new ShortLink(code, normalizedUrl, userId, now, expiresAt, maxClicks);
            repo.save(link);
            return link;
        });
    }

    @Override
    public OpenResult open(String codeOrShortUrl) {
        String code;
        try {
            code = shortUrlParser.extractCode(codeOrShortUrl);
        } catch (IllegalArgumentException e) {
            return OpenResult.failed(e.getMessage());
        }

        Instant now = Instant.now(clock);

        OpenAttemptResult r = repo.attemptOpen(code, now);

        if (r.getStatus() == OpenAttemptStatus.NOT_FOUND) {
            return OpenResult.failed("Ссылка не найдена или уже удалена: " + code);
        }

        ShortLink link = r.getLink().orElseThrow();

        switch (r.getStatus()) {
            case EXPIRED_TTL -> {
                notifyOwner(link.getOwnerId(), link, NotificationType.EXPIRED_BY_TTL,
                        "Ссылка протухла по TTL и была удалена. Создайте новую при необходимости.");
                return OpenResult.failed("Ссылка недоступна: истёк срок жизни (TTL).");
            }
            case EXPIRED_CLICKS -> {
                notifyOwner(link.getOwnerId(), link, NotificationType.EXPIRED_BY_CLICKS,
                        "Достигнут лимит переходов — ссылка заблокирована и удалена. Создайте новую при необходимости.");
                return OpenResult.failed("Ссылка недоступна: исчерпан лимит переходов.");
            }
            case SUCCESS -> {
                // Try to open browser
                try {
                    browserOpener.open(link.getOriginalUrl());
                } catch (IOException e) {
                    // We still consider the open attempt successful, but show an error.
                    return OpenResult.ok(link.getOriginalUrl(),
                            "Ссылка найдена, но браузер открыть не удалось: " + e.getMessage()
                                    + "\nОткройте вручную: " + link.getOriginalUrl());
                }

                // If it was the last allowed click: notify owner now
                if (r.becameExpiredByClicks()) {
                    notifyOwner(link.getOwnerId(), link, NotificationType.EXPIRED_BY_CLICKS,
                            "Достигнут лимит переходов — после этого перехода ссылка стала недоступна и была удалена.");
                }

                return OpenResult.ok(link.getOriginalUrl(), "Открываю: " + link.getOriginalUrl());
            }
            default -> {
                return OpenResult.failed("Неизвестный статус открытия ссылки");
            }
        }
    }

    @Override
    public List<ShortLink> listUserLinks(UUID userId) {
        return repo.findByOwner(userId);
    }

    @Override
    public ShortLink updateMaxClicks(UUID userId, String codeOrShortUrl, int newMaxClicks) {
        validateMaxClicks(newMaxClicks);
        String code = shortUrlParser.extractCode(codeOrShortUrl);

        ShortLink link = repo.findByCode(code)
                .orElseThrow(() -> new ServiceError("Ссылка не найдена или уже удалена: " + code));

        if (!link.getOwnerId().equals(userId)) {
            throw new ServiceError("Недостаточно прав: редактировать можно только свои ссылки.");
        }

        // If link already has more clicks than new limit, it will expire on next open,
        // but we still allow setting (real systems might forbid it).
        link.setMaxClicks(newMaxClicks);
        return link;
    }

    @Override
    public void delete(UUID userId, String codeOrShortUrl) {
        String code = shortUrlParser.extractCode(codeOrShortUrl);

        ShortLink link = repo.findByCode(code)
                .orElseThrow(() -> new ServiceError("Ссылка не найдена или уже удалена: " + code));

        if (!link.getOwnerId().equals(userId)) {
            throw new ServiceError("Недостаточно прав: удалять можно только свои ссылки.");
        }

        boolean removed = repo.deleteByCode(code);
        if (removed) {
            notifyOwner(userId, link, NotificationType.DELETED_BY_OWNER, "Ссылка удалена владельцем.");
        }
    }

    private void validateMaxClicks(int maxClicks) {
        if (maxClicks < 1) {
            throw new IllegalArgumentException("maxClicks должен быть >= 1");
        }
        if (maxClicks > maxClicksUpperBound) {
            throw new IllegalArgumentException("maxClicks слишком большой (верхняя граница: " + maxClicksUpperBound + ")");
        }
    }

    private void notifyOwner(UUID userId, ShortLink link, NotificationType type, String msg) {
        notificationCenter.add(userId, new Notification(
                type,
                link.getCode(),
                link.getOriginalUrl(),
                Instant.now(clock),
                msg
        ));
    }

    private String generateUniqueCode() {
        // If repo is InMemoryLinkRepository, we can check fast with existsCode
        // Otherwise we just try to insert and check by findByCode.
        int length = codeLength;
        for (int attempt = 0; attempt < 10_000; attempt++) {
            String code = generator.generate(length);

            boolean exists;
            if (repo instanceof InMemoryLinkRepository inMem) {
                exists = inMem.existsCode(code);
            } else {
                exists = repo.findByCode(code).isPresent();
            }

            if (!exists) return code;

            // Very rare collision — increase length a bit
            if (attempt % 1000 == 999) {
                length = Math.min(length + 1, 12);
            }
        }
        throw new IllegalStateException("Cannot generate a unique short code. Try again.");
    }
}

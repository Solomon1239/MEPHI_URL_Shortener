package ru.promo.shortener.core.service;

import ru.promo.shortener.core.model.ShortLink;

import java.util.List;
import java.util.UUID;

public interface LinkService {

    /**
     * Create a short link for a user.
     * If the same user already shortened the same URL and the link is still active,
     * the same short link is returned (idempotency for better UX).
     */
    ShortLink create(UUID userId, String originalUrl, Integer maxClicksOrNull);

    /**
     * Open/redirect by code. Any user can open.
     * @return original URL if open allowed (and it will also try to open the browser)
     */
    OpenResult open(String codeOrShortUrl);

    List<ShortLink> listUserLinks(UUID userId);

    ShortLink updateMaxClicks(UUID userId, String codeOrShortUrl, int newMaxClicks);

    void delete(UUID userId, String codeOrShortUrl);
}

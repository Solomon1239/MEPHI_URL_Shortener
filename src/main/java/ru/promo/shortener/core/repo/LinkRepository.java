package ru.promo.shortener.core.repo;

import ru.promo.shortener.core.model.ShortLink;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LinkRepository {

    Optional<ShortLink> findByCode(String code);

    Optional<ShortLink> findByOwnerAndUrl(UUID ownerId, String originalUrl);

    ShortLink save(ShortLink link);

    boolean deleteByCode(String code);

    List<ShortLink> findByOwner(UUID ownerId);

    /**
     * Atomic open attempt:
     * - checks TTL
     * - checks click limit
     * - increments clicks if allowed
     * - deletes link if it becomes unavailable (by TTL or clicks)
     */
    OpenAttemptResult attemptOpen(String code, Instant now);

    /**
     * Remove all links expired by TTL at time 'now'.
     * @return removed links (so service can notify owners)
     */
    List<ShortLink> deleteExpiredByTtl(Instant now);
}

package ru.promo.shortener.infra.repo;

import ru.promo.shortener.core.model.LinkStatus;
import ru.promo.shortener.core.model.ShortLink;
import ru.promo.shortener.core.repo.LinkRepository;
import ru.promo.shortener.core.repo.OpenAttemptResult;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class InMemoryLinkRepository implements LinkRepository {

    private final Map<String, ShortLink> byCode = new ConcurrentHashMap<>();
    private final Map<UUID, Set<String>> ownerToCodes = new ConcurrentHashMap<>();
    private final Map<UUID, Map<String, String>> ownerToUrlToCode = new ConcurrentHashMap<>();

    @Override
    public Optional<ShortLink> findByCode(String code) {
        return Optional.ofNullable(byCode.get(code));
    }

    @Override
    public Optional<ShortLink> findByOwnerAndUrl(UUID ownerId, String originalUrl) {
        Map<String, String> urlToCode = ownerToUrlToCode.get(ownerId);
        if (urlToCode == null)
            return Optional.empty();
        String code = urlToCode.get(originalUrl);
        if (code == null)
            return Optional.empty();

        return findByCode(code).filter(l -> l.getStatus() == LinkStatus.ACTIVE);
    }

    @Override
    public synchronized ShortLink save(ShortLink link) {
        byCode.put(link.getCode(), link);

        ownerToCodes.computeIfAbsent(link.getOwnerId(), k -> ConcurrentHashMap.newKeySet()).add(link.getCode());

        ownerToUrlToCode
                .computeIfAbsent(link.getOwnerId(), k -> new ConcurrentHashMap<>())
                .put(link.getOriginalUrl(), link.getCode());

        return link;
    }

    @Override
    public synchronized boolean deleteByCode(String code) {
        ShortLink removed = byCode.remove(code);
        if (removed == null)
            return false;

        removed.mark(LinkStatus.DELETED);

        Set<String> codes = ownerToCodes.get(removed.getOwnerId());
        if (codes != null) {
            codes.remove(code);
        }

        Map<String, String> urlToCode = ownerToUrlToCode.get(removed.getOwnerId());
        if (urlToCode != null) {
            urlToCode.values().removeIf(v -> v.equals(code));
        }

        return true;
    }

    @Override
    public List<ShortLink> findByOwner(UUID ownerId) {
        Set<String> codes = ownerToCodes.getOrDefault(ownerId, Set.of());
        List<ShortLink> result = new ArrayList<>();
        for (String code : codes) {
            ShortLink link = byCode.get(code);
            if (link != null)
                result.add(link);
        }
        result.sort(Comparator.comparing(ShortLink::getCreatedAt).reversed());
        return result;
    }

    @Override
    public synchronized OpenAttemptResult attemptOpen(String code, Instant now) {
        ShortLink link = byCode.get(code);
        if (link == null)
            return OpenAttemptResult.notFound();

        if (link.getStatus() == LinkStatus.EXPIRED_CLICKS) {
            return OpenAttemptResult.expiredByClicks(link);
        }
        if (link.getStatus() == LinkStatus.DELETED) {
            return OpenAttemptResult.notFound();
        }

        // TTL check
        if (link.isExpiredByTtl(now)) {
            deleteByCode(code);
            link.mark(LinkStatus.EXPIRED_TTL);
            return OpenAttemptResult.expiredByTtl(link);
        }

        // Clicks check
        int clicks = link.getClickCount();
        int maxClicks = link.getMaxClicks();

        if (clicks >= maxClicks) {
            link.mark(LinkStatus.EXPIRED_CLICKS);
            return OpenAttemptResult.expiredByClicks(link);
        }
        int newClicks = link.incrementClickCount();

        boolean becameExpiredByClicks = (newClicks >= maxClicks);
        if (becameExpiredByClicks) {
            link.mark(LinkStatus.EXPIRED_CLICKS);
        }

        return OpenAttemptResult.success(link, becameExpiredByClicks);
    }

    @Override
    public synchronized List<ShortLink> deleteExpiredByTtl(Instant now) {
        List<ShortLink> removed = new ArrayList<>();
        for (ShortLink link : new ArrayList<>(byCode.values())) {
            if (link.isExpiredByTtl(now)) {
                boolean ok = deleteByCode(link.getCode());
                if (ok) {
                    link.mark(LinkStatus.EXPIRED_TTL);
                    removed.add(link);
                }
            }
        }
        return removed;
    }

    public boolean existsCode(String code) {
        return byCode.containsKey(code);
    }
}

package ru.promo.shortener.core.service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

/**
 * In-memory notifications (per user).
 * CLI can display them immediately and/or via 'notifications' command.
 */
public final class NotificationCenter {
    private final int maxPerUser;
    private final Map<UUID, Deque<Notification>> perUser = new ConcurrentHashMap<>();

    public NotificationCenter(int maxPerUser) {
        if (maxPerUser < 1) throw new IllegalArgumentException("maxPerUser must be >= 1");
        this.maxPerUser = maxPerUser;
    }

    public void add(UUID userId, Notification notification) {
        Deque<Notification> q = perUser.computeIfAbsent(userId, k -> new ConcurrentLinkedDeque<>());
        q.addLast(notification);

        // cap size
        while (q.size() > maxPerUser) {
            q.pollFirst();
        }
    }

    /**
     * Take and remove all notifications for the user.
     */
    public List<Notification> drain(UUID userId) {
        Deque<Notification> q = perUser.get(userId);
        if (q == null || q.isEmpty()) return List.of();
        List<Notification> result = new ArrayList<>();
        Notification n;
        while ((n = q.pollFirst()) != null) {
            result.add(n);
        }
        return result;
    }

    public int count(UUID userId) {
        Deque<Notification> q = perUser.get(userId);
        return q == null ? 0 : q.size();
    }
}

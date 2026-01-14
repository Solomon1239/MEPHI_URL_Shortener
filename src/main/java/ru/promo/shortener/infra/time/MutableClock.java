package ru.promo.shortener.infra.time;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Objects;

public final class MutableClock extends Clock {
    private Instant instant;
    private final ZoneId zone;

    public MutableClock(Instant initialInstant, ZoneId zone) {
        this.instant = Objects.requireNonNull(initialInstant);
        this.zone = Objects.requireNonNull(zone);
    }

    public static MutableClock ofUtc(Instant initialInstant) {
        return new MutableClock(initialInstant, ZoneId.of("UTC"));
    }

    public void plusSeconds(long seconds) {
        this.instant = this.instant.plusSeconds(seconds);
    }

    public void setInstant(Instant newInstant) {
        this.instant = Objects.requireNonNull(newInstant);
    }

    @Override
    public ZoneId getZone() {
        return zone;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return new MutableClock(instant, zone);
    }

    @Override
    public Instant instant() {
        return instant;
    }
}

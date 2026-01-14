package ru.promo.shortener.testdoubles;

import ru.promo.shortener.core.service.ShortCodeGenerator;

import java.util.concurrent.atomic.AtomicInteger;

public final class SequenceShortCodeGenerator implements ShortCodeGenerator {

    private final AtomicInteger seq = new AtomicInteger(0);

    @Override
    public String generate(int length) {
        int n = seq.incrementAndGet();
        String base = "CODE" + String.format("%04d", n);
        if (base.length() == length)
            return base;
        if (base.length() > length)
            return base.substring(0, length);

        // pad
        return base + "X".repeat(length - base.length());
    }
}

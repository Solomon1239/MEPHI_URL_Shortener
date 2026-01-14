package ru.promo.shortener.core;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.promo.shortener.core.model.ShortLink;
import ru.promo.shortener.core.service.*;
import ru.promo.shortener.infra.cleaner.ExpiredLinkCleaner;
import ru.promo.shortener.infra.repo.InMemoryLinkRepository;
import ru.promo.shortener.infra.time.MutableClock;
import ru.promo.shortener.testdoubles.FakeBrowserOpener;
import ru.promo.shortener.testdoubles.SequenceShortCodeGenerator;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

public class LinkServiceTest {

    private InMemoryLinkRepository repo;
    private NotificationCenter notificationCenter;
    private FakeBrowserOpener browser;
    private MutableClock clock;
    private LinkService service;
    private ShortUrlParser parser;

    @BeforeEach
    void setUp() {
        repo = new InMemoryLinkRepository();
        notificationCenter = new NotificationCenter(100);
        browser = new FakeBrowserOpener();
        clock = MutableClock.ofUtc(Instant.parse("2026-01-13T10:00:00Z"));

        parser = new ShortUrlParser("http://clck.ru/");
        service = new LinkServiceImpl(
                repo,
                new SequenceShortCodeGenerator(),
                new UrlValidator(),
                notificationCenter,
                parser,
                browser,
                clock,
                7,
                10,
                10,
                1_000_000);
    }

    @Test
    void createStoresLinkAndReturnsShortUrl() {
        UUID u = UUID.randomUUID();
        ShortLink link = service.create(u, "https://example.com/a", 5);

        assertThat(link.getCode()).isNotBlank();
        assertThat(link.getOwnerId()).isEqualTo(u);
        assertThat(link.getOriginalUrl()).isEqualTo("https://example.com/a");
        assertThat(service.listUserLinks(u)).hasSize(1);
    }

    @Test
    void sameUserSameUrlReturnsSameCode_idempotent() {
        UUID u = UUID.randomUUID();

        ShortLink a = service.create(u, "https://example.com/a", 5);
        ShortLink b = service.create(u, "https://example.com/a", 999);

        assertThat(b.getCode()).isEqualTo(a.getCode());
        assertThat(service.listUserLinks(u)).hasSize(1);
        assertThat(b.getMaxClicks()).isEqualTo(5);
    }

    @Test
    void differentUsersSameUrlGetDifferentCodes() {
        UUID u1 = UUID.randomUUID();
        UUID u2 = UUID.randomUUID();

        ShortLink a = service.create(u1, "https://example.com/a", 5);
        ShortLink b = service.create(u2, "https://example.com/a", 5);

        assertThat(a.getCode()).isNotEqualTo(b.getCode());
    }

    @Test
    void openIncrementsClicksAndOpensBrowser() {
        UUID u = UUID.randomUUID();
        ShortLink link = service.create(u, "https://example.com/a", 3);

        OpenResult r = service.open(link.getCode());

        assertThat(r.isOpened()).isTrue();
        assertThat(browser.openedUrls()).containsExactly("https://example.com/a");
        assertThat(link.getClickCount()).isEqualTo(1);
    }

    @Test
    void openAllowsExactlyMaxClicks_thenBlocks() {
        UUID u = UUID.randomUUID();
        ShortLink link = service.create(u, "https://example.com/a", 2);

        assertThat(service.open(link.getCode()).isOpened()).isTrue();
        assertThat(service.open(link.getCode()).isOpened()).isTrue();

        OpenResult third = service.open(link.getCode());
        assertThat(third.isOpened()).isFalse();
        assertThat(third.getMessage()).contains("исчерпан лимит");
    }

    @Test
    void whenLimitReached_ownerGetsNotification() {
        UUID owner = UUID.randomUUID();
        ShortLink link = service.create(owner, "https://example.com/a", 1);

        service.open(link.getCode()); // last allowed

        List<Notification> notes = notificationCenter.drain(owner);
        assertThat(notes).hasSize(1);
        assertThat(notes.get(0).getType()).isEqualTo(NotificationType.EXPIRED_BY_CLICKS);
    }

    @Test
    void ttlExpiryBlocksOpen_andNotifiesOwner() {
        UUID owner = UUID.randomUUID();
        ShortLink link = service.create(owner, "https://example.com/a", 10);

        clock.plusSeconds(11); // past ttl

        OpenResult r = service.open(link.getCode());
        assertThat(r.isOpened()).isFalse();
        assertThat(r.getMessage()).contains("TTL");

        List<Notification> notes = notificationCenter.drain(owner);
        assertThat(notes).hasSize(1);
        assertThat(notes.get(0).getType()).isEqualTo(NotificationType.EXPIRED_BY_TTL);
    }

    @Test
    void cleanerRemovesExpiredLinks_andNotifiesOwner() {
        UUID owner = UUID.randomUUID();
        ShortLink link = service.create(owner, "https://example.com/a", 10);

        ExpiredLinkCleaner cleaner = new ExpiredLinkCleaner(repo, notificationCenter, clock);

        clock.plusSeconds(11); // expired
        cleaner.runOnce();

        assertThat(service.open(link.getCode()).isOpened()).isFalse();

        List<Notification> notes = notificationCenter.drain(owner);
        assertThat(notes).isNotEmpty();
        assertThat(notes.stream().anyMatch(n -> n.getType() == NotificationType.EXPIRED_BY_TTL)).isTrue();
    }

    @Test
    void updateLimitOnlyOwner() {
        UUID owner = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        ShortLink link = service.create(owner, "https://example.com/a", 10);

        assertThatThrownBy(() -> service.updateMaxClicks(other, link.getCode(), 5))
                .isInstanceOf(ServiceError.class)
                .hasMessageContaining("только свои");
    }

    @Test
    void deleteOnlyOwner() {
        UUID owner = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        ShortLink link = service.create(owner, "https://example.com/a", 10);

        assertThatThrownBy(() -> service.delete(other, link.getCode()))
                .isInstanceOf(ServiceError.class);

        service.delete(owner, link.getCode());

        assertThat(service.open(link.getCode()).isOpened()).isFalse();
    }

    @Test
    void listReturnsOnlyOwnersLinks() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        service.create(a, "https://example.com/a", 10);
        service.create(b, "https://example.com/b", 10);

        assertThat(service.listUserLinks(a)).hasSize(1);
        assertThat(service.listUserLinks(b)).hasSize(1);
    }

    @Test
    void urlValidationRejectsNonHttp() {
        UUID u = UUID.randomUUID();

        assertThatThrownBy(() -> service.create(u, "ftp://example.com/a", 10))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("http/https");
    }

    @Test
    void parseCodeFromFullShortUrl() {
        UUID u = UUID.randomUUID();
        ShortLink link = service.create(u, "https://example.com/a", 10);

        String shortUrl = parser.toShortUrl(link.getCode());
        assertThat(shortUrl).startsWith("http://clck.ru/");

        assertThat(service.open(shortUrl).isOpened()).isTrue();
    }

    @Test
    void updateLimitRejectsTooSmall() {
        UUID u = UUID.randomUUID();
        ShortLink link = service.create(u, "https://example.com/a", 10);

        assertThatThrownBy(() -> service.updateMaxClicks(u, link.getCode(), 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(">= 1");
    }

    @Test
    void createRejectsTooBigLimit() {
        UUID u = UUID.randomUUID();

        assertThatThrownBy(() -> service.create(u, "https://example.com/a", 1_000_001))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("верхняя граница");
    }

    @Test
    void browserFailureStillReturnsHelpfulMessage() {
        UUID u = UUID.randomUUID();
        browser.setFail(true);

        ShortLink link = service.create(u, "https://example.com/a", 10);
        OpenResult r = service.open(link.getCode());

        assertThat(r.isOpened()).isTrue();
        assertThat(r.getMessage()).contains("Откройте вручную");
    }
}

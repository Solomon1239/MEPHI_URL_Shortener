package ru.promo.shortener;

import ru.promo.shortener.core.repo.LinkRepository;
import ru.promo.shortener.core.service.*;
import ru.promo.shortener.infra.browser.BrowserOpener;
import ru.promo.shortener.infra.browser.DesktopBrowserOpener;
import ru.promo.shortener.infra.cleaner.ExpiredLinkCleaner;
import ru.promo.shortener.infra.config.AppConfig;
import ru.promo.shortener.infra.config.PropertiesConfigLoader;
import ru.promo.shortener.infra.generator.RandomBase62ShortCodeGenerator;
import ru.promo.shortener.infra.repo.InMemoryLinkRepository;
import ru.promo.shortener.infra.user.UserIdentityStore;
import ru.promo.shortener.ui.cli.CliApp;

import java.nio.file.Path;
import java.time.Clock;
import java.util.UUID;

public final class Main {

    public static void main(String[] args) throws Exception {
        Path externalConfig = args.length >= 1 ? Path.of(args[0]) : null;

        AppConfig cfg = PropertiesConfigLoader.load(externalConfig);

        // ===== Infra/Core wiring =====
        Clock clock = Clock.systemUTC();

        LinkRepository repo = new InMemoryLinkRepository();
        NotificationCenter notificationCenter = new NotificationCenter(cfg.getNotificationsMax());
        ShortCodeGenerator generator = new RandomBase62ShortCodeGenerator();
        UrlValidator urlValidator = new UrlValidator();
        ShortUrlParser shortUrlParser = new ShortUrlParser(cfg.getBaseUrl());
        BrowserOpener browserOpener = new DesktopBrowserOpener();

        LinkService linkService = new LinkServiceImpl(
                repo,
                generator,
                urlValidator,
                notificationCenter,
                shortUrlParser,
                browserOpener,
                clock,
                cfg.getCodeLength(),
                cfg.getTtlSeconds(),
                cfg.getDefaultMaxClicks(),
                cfg.getMaxClicksUpperBound());

        // User identity (UUID)
        Path userIdFile = Path.of(System.getProperty("user.home")).resolve(cfg.getUserIdFile());
        UserIdentityStore identityStore = new UserIdentityStore(userIdFile);

        UUID userId = identityStore.read().orElseGet(() -> {
            try {
                UUID newId = UUID.randomUUID();
                identityStore.write(newId);
                return newId;
            } catch (Exception e) {
                return UUID.randomUUID();
            }
        });

        // TTL cleaner
        ExpiredLinkCleaner cleaner = new ExpiredLinkCleaner(repo, notificationCenter, clock);
        cleaner.start(cfg.getCleanupIntervalSeconds());

        // UI
        CliApp app = new CliApp(linkService, notificationCenter, shortUrlParser, identityStore, userId);

        try {
            app.run();
        } finally {
            cleaner.close();
        }
    }
}

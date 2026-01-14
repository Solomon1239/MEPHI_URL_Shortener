package ru.promo.shortener.ui.cli;

import ru.promo.shortener.core.model.ShortLink;
import ru.promo.shortener.core.service.LinkService;
import ru.promo.shortener.core.service.Notification;
import ru.promo.shortener.core.service.NotificationCenter;
import ru.promo.shortener.core.service.ServiceError;
import ru.promo.shortener.core.service.ShortUrlParser;
import ru.promo.shortener.infra.user.UserIdentityStore;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CliApp {

    private static final Pattern TOKEN_PATTERN = Pattern.compile("\"([^\"]*)\"|(\\S+)");

    private final LinkService linkService;
    private final NotificationCenter notificationCenter;
    private final ShortUrlParser shortUrlParser;
    private final UserIdentityStore identityStore;

    private UUID currentUserId;

    public CliApp(LinkService linkService,
                  NotificationCenter notificationCenter,
                  ShortUrlParser shortUrlParser,
                  UserIdentityStore identityStore,
                  UUID initialUserId) {
        this.linkService = linkService;
        this.notificationCenter = notificationCenter;
        this.shortUrlParser = shortUrlParser;
        this.identityStore = identityStore;
        this.currentUserId = initialUserId;
    }

    public void run() {
        printBanner();
        printHelp();

        Scanner sc = new Scanner(System.in);

        while (true) {
            showPendingNotifications();

            System.out.print("\n[" + currentUserId + "] > ");
            String line;
            try {
                line = sc.nextLine();
            } catch (NoSuchElementException e) {
                // EOF
                System.out.println("\nBye!");
                return;
            }

            List<String> args = tokenize(line);
            if (args.isEmpty()) continue;

            String cmd = args.get(0).toLowerCase(Locale.ROOT);

            try {
                switch (cmd) {
                    case "help", "h" -> printHelp();
                    case "exit", "quit", "q" -> {
                        System.out.println("Bye!");
                        return;
                    }

                    // user commands
                    case "user" -> handleUser(args);

                    // links
                    case "create" -> handleCreate(args);
                    case "open" -> handleOpen(args);
                    case "list" -> handleList();
                    case "info" -> handleInfo(args);
                    case "update" -> handleUpdate(args);
                    case "delete" -> handleDelete(args);
                    case "notifications" -> showAllNotifications();

                    default -> System.out.println("Неизвестная команда. Введите 'help' для списка команд.");
                }
            } catch (IllegalArgumentException e) {
                System.out.println("Ошибка ввода: " + e.getMessage());
            } catch (ServiceError e) {
                System.out.println("Ошибка: " + e.getMessage());
            } catch (Exception e) {
                System.out.println("Неожиданная ошибка: " + e.getMessage());
            }
        }
    }

    private void handleUser(List<String> args) throws IOException {
        if (args.size() == 1 || args.get(1).equalsIgnoreCase("show")) {
            System.out.println("Текущий пользователь: " + currentUserId);
            System.out.println("UUID хранится в файле: " + identityStore.getFilePath());
            return;
        }

        String sub = args.get(1).toLowerCase(Locale.ROOT);
        switch (sub) {
            case "new" -> {
                currentUserId = UUID.randomUUID();
                identityStore.write(currentUserId);
                System.out.println("Создан новый пользователь и сохранён как текущий: " + currentUserId);
            }
            case "use" -> {
                if (args.size() < 3) {
                    throw new IllegalArgumentException("Использование: user use <uuid>");
                }
                currentUserId = UUID.fromString(args.get(2));
                identityStore.write(currentUserId);
                System.out.println("Текущий пользователь переключён на: " + currentUserId);
            }
            default -> throw new IllegalArgumentException("user: доступно show|new|use <uuid>");
        }
    }

    private void handleCreate(List<String> args) {
        if (args.size() < 2) {
            throw new IllegalArgumentException("Использование: create <url> [maxClicks]\n" +
                    "Подсказка: если URL содержит пробелы — возьмите в кавычки: create \"https://example.com/a b\" 5");
        }
        String url = args.get(1);
        Integer maxClicks = null;
        if (args.size() >= 3) {
            maxClicks = Integer.parseInt(args.get(2));
        }

        ShortLink link = linkService.create(currentUserId, url, maxClicks);

        System.out.println("Готово!");
        System.out.println("Короткая ссылка: " + shortUrlParser.toShortUrl(link.getCode()));
        System.out.println("Оригинал: " + link.getOriginalUrl());
        System.out.println("Лимит переходов: " + link.getMaxClicks());
        System.out.println("Истекает: " + link.getExpiresAt());
    }

    private void handleOpen(List<String> args) {
        if (args.size() < 2) {
            throw new IllegalArgumentException("Использование: open <code|shortUrl>");
        }
        var result = linkService.open(args.get(1));
        System.out.println(result.getMessage());
    }

    private void handleList() {
        List<ShortLink> links = linkService.listUserLinks(currentUserId);
        if (links.isEmpty()) {
            System.out.println("У вас пока нет активных ссылок.");
            return;
        }

        System.out.println("Ваши активные ссылки:");
        for (ShortLink link : links) {
            System.out.println(" - " + shortUrlParser.toShortUrl(link.getCode())
                    + " | clicks: " + link.getClickCount() + "/" + link.getMaxClicks()
                    + " | expires: " + link.getExpiresAt()
                    + " | original: " + link.getOriginalUrl());
        }
    }

    private void handleInfo(List<String> args) {
        if (args.size() < 2) {
            throw new IllegalArgumentException("Использование: info <code|shortUrl>");
        }
        String code = shortUrlParser.extractCode(args.get(1));

        // LinkService intentionally hides direct access; for demo we can infer by listing
        List<ShortLink> links = linkService.listUserLinks(currentUserId);
        Optional<ShortLink> found = links.stream().filter(l -> l.getCode().equals(code)).findFirst();
        if (found.isEmpty()) {
            System.out.println("Ссылка не найдена среди ваших активных ссылок (возможно, удалена/протухла).");
            return;
        }

        ShortLink link = found.get();
        System.out.println("Короткая ссылка: " + shortUrlParser.toShortUrl(link.getCode()));
        System.out.println("Оригинал: " + link.getOriginalUrl());
        System.out.println("Создана: " + link.getCreatedAt());
        System.out.println("Истекает: " + link.getExpiresAt() + " (через ~" + humanDuration(link.getExpiresAt()) + ")");
        System.out.println("Переходы: " + link.getClickCount() + "/" + link.getMaxClicks());
    }

    private void handleUpdate(List<String> args) {
        if (args.size() < 3) {
            throw new IllegalArgumentException("Использование: update <code|shortUrl> <newMaxClicks>");
        }
        String codeOrUrl = args.get(1);
        int newMax = Integer.parseInt(args.get(2));

        ShortLink updated = linkService.updateMaxClicks(currentUserId, codeOrUrl, newMax);
        System.out.println("Обновлено. Новый лимит: " + updated.getMaxClicks());
    }

    private void handleDelete(List<String> args) {
        if (args.size() < 2) {
            throw new IllegalArgumentException("Использование: delete <code|shortUrl>");
        }
        linkService.delete(currentUserId, args.get(1));
        System.out.println("Удалено.");
    }

    private void showPendingNotifications() {
        int count = notificationCenter.count(currentUserId);
        if (count == 0) return;

        List<Notification> list = notificationCenter.drain(currentUserId);
        System.out.println("\n=== Уведомления (" + list.size() + ") ===");
        for (Notification n : list) {
            System.out.println(" - " + n);
        }
        System.out.println("===========================");
    }

    private void showAllNotifications() {
        // In this simple implementation we already drain them automatically.
        // So we just show pending if any.
        showPendingNotifications();
        if (notificationCenter.count(currentUserId) == 0) {
            System.out.println("Нет новых уведомлений.");
        }
    }

    private static void printBanner() {
        System.out.println("==============================================");
        System.out.println("  URL Shortener CLI (Promo IT test project)");
        System.out.println("==============================================");
    }

    private static void printHelp() {
        System.out.println("""
Команды:
  help                         - помощь
  exit                         - выход

  user show                    - показать текущий UUID пользователя
  user new                     - создать нового пользователя (UUID) и переключиться
  user use <uuid>              - переключиться на указанный UUID

  create <url> [maxClicks]     - создать короткую ссылку
  open <code|shortUrl>         - открыть ссылку в браузере
  list                         - список ваших активных ссылок
  info <code|shortUrl>         - подробности о вашей активной ссылке
  update <code|shortUrl> <n>   - изменить лимит переходов (только владелец)
  delete <code|shortUrl>       - удалить ссылку (только владелец)
  notifications                - показать уведомления (обычно показываются автоматически)

Примеры:
  create https://ru.stackoverflow.com 3
  open http://clck.ru/Ab12CdE
  user new
  create https://ru.stackoverflow.com 3  (другой пользователь получит другой short-code)
""");
    }

    private static List<String> tokenize(String line) {
        if (line == null) return List.of();
        String trimmed = line.trim();
        if (trimmed.isEmpty()) return List.of();

        List<String> tokens = new ArrayList<>();
        Matcher m = TOKEN_PATTERN.matcher(trimmed);
        while (m.find()) {
            String quoted = m.group(1);
            String plain = m.group(2);
            tokens.add(quoted != null ? quoted : plain);
        }
        return tokens;
    }

    private static String humanDuration(Instant future) {
        Instant now = Instant.now();
        if (future.isBefore(now)) return "0s";
        Duration d = Duration.between(now, future);
        long seconds = d.getSeconds();
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        long sec = seconds % 60;
        if (hours > 0) return hours + "h " + minutes + "m";
        if (minutes > 0) return minutes + "m " + sec + "s";
        return sec + "s";
    }
}

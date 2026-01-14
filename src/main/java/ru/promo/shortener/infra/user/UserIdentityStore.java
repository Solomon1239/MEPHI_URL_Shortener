package ru.promo.shortener.infra.user;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;

public final class UserIdentityStore {
    private final Path filePath;

    public UserIdentityStore(Path filePath) {
        this.filePath = filePath;
    }

    public Optional<UUID> read() {
        if (!Files.exists(filePath))
            return Optional.empty();
        try {
            String text = Files.readString(filePath, StandardCharsets.UTF_8).trim();
            if (text.isEmpty())
                return Optional.empty();
            return Optional.of(UUID.fromString(text));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    public void write(UUID userId) throws IOException {
        Files.createDirectories(filePath.getParent());
        Files.writeString(filePath, userId.toString(), StandardCharsets.UTF_8);
    }

    public Path getFilePath() {
        return filePath;
    }
}

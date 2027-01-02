package team.spark108.models;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import net.minecraftforge.common.config.Configuration;
import ru.spark108.core.ConfigManager;
import ru.spark108.core.ConfigurationSection;

final class ModelsConfig {
    private static final String KEY = "disableCrafting";
    private static final ConfigurationSection CONFIG = new ConfigurationSection("models")
            .describe("Статуи", "Рецепты статуй и смена позы Тору в сетке крафта.")
            .add(KEY, false, "Отключить крафт статуй",
                    "Отключает все рецепты статуй, включая смену позы. Задайте одинаковое значение на клиенте и сервере и перезапустите их.");

    private ModelsConfig() {}

    static void register(File suggestedFile) {
        Path legacy = suggestedFile.toPath();
        try {
            migrate(legacy);
        } catch (IOException failure) {
            throw new UncheckedIOException("Не удалось перенести настройки из " + legacy, failure);
        }
        ConfigManager.register(CONFIG);
    }

    private static void migrate(Path legacy) throws IOException {
        Path directory = legacy.resolveSibling("spark108/models");
        Path json = directory.resolve("config.json");
        if (!Files.isRegularFile(legacy)
                || !Files.notExists(directory.resolve("config.json5"), LinkOption.NOFOLLOW_LINKS)
                || !Files.notExists(json, LinkOption.NOFOLLOW_LINKS)) {
            return;
        }
        Configuration config = new Configuration(legacy.toFile());
        boolean disabled = config.getBoolean(KEY, Configuration.CATEGORY_GENERAL, false, "");
        // Supply Core's legacy import before registration so its first JSON5 write already has the CFG value.
        Files.createDirectories(directory);
        Path temporary = Files.createTempFile(directory, ".models-", ".tmp");
        try {
            String document = "{\"" + KEY + "\": " + disabled + "}\n";
            Files.write(temporary, document.getBytes(StandardCharsets.UTF_8));
            Files.move(temporary, json);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    static boolean craftingEnabled() {
        return !CONFIG.get(KEY, Boolean.class);
    }
}

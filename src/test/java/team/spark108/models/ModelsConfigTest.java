package team.spark108.models;

import cpw.mods.fml.relauncher.FMLInjectionData;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Test;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;
import ru.spark108.core.ConfigManager;
import ru.spark108.core.ConfigEditor;
import ru.spark108.core.ConfigTestAccess;
import ru.spark108.core.ConfigurationSection;

import static org.junit.Assert.*;

public class ModelsConfigTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();

    private static final byte[] CFG = "general {\n    B:disableCrafting=true\n}\n".getBytes(StandardCharsets.UTF_8);

    private void register(Path root) throws Exception {
        ConfigTestAccess.initialize(root);
        // Forge resolves configuration paths against the game directory set by LaunchWrapper.
        Field home = FMLInjectionData.class.getDeclaredField("minecraftHome");
        home.setAccessible(true);
        Object previous = home.get(null);
        try {
            home.set(null, root.toFile());
            ModelsConfig.register(root.resolve("spark108models.cfg").toFile());
        } finally {
            home.set(null, previous);
        }
    }

    @Test
    public void importsOnceAndUsesCoreForResetAndReload() throws Exception {
        Path root = folder.getRoot().toPath();
        Path legacy = Files.write(root.resolve("spark108models.cfg"), CFG);
        Path target = root.resolve("spark108/models/config.json5");
        register(root);
        Path backup = target.resolveSibling("config.json");
        byte[] imported = Files.readAllBytes(backup);
        assertTrue(ConfigManager.parseJson5(new String(imported, StandardCharsets.UTF_8)).get("disableCrafting").getAsBoolean());
        String text = new String(Files.readAllBytes(target), StandardCharsets.UTF_8);
        assertTrue(text.contains("// Отключить крафт статуй"));
        assertTrue(ConfigManager.parseJson5(text).get("disableCrafting").getAsBoolean());
        ConfigurationSection section = ConfigManager.get("models");
        ConfigurationSection.Display label = ConfigTestAccess.catalogLabel(section);
        assertEquals("Статуи", label.title());
        assertFalse(label.description().isEmpty());
        ConfigEditor.Response file = ConfigTestAccess.open(section);
        assertEquals(section.getKeys(), file.labels.keySet());
        assertEquals(1, file.values().entrySet().size());
        assertTrue(file.values().has("disableCrafting"));
        assertEquals("Отключить крафт статуй", file.labels.get("disableCrafting").title());
        assertTrue(file.labels.get("disableCrafting").description().contains("перезапустите"));
        assertFalse(ModelsConfig.craftingEnabled());
        assertArrayEquals(CFG, Files.readAllBytes(legacy));

        ConfigTestAccess.reset(section, "disableCrafting");
        ConfigTestAccess.reload(section);
        assertTrue(ModelsConfig.craftingEnabled());
        assertArrayEquals(imported, Files.readAllBytes(backup));
        Files.write(target, "{\"disableCrafting\":true}".getBytes(StandardCharsets.UTF_8));
        ConfigTestAccess.reload(section);
        assertFalse(ModelsConfig.craftingEnabled());
    }

    @Test
    public void freshInstallCreatesOnlyJson5() throws Exception {
        Path root = folder.getRoot().toPath();
        register(root);
        assertTrue(ModelsConfig.craftingEnabled());
        assertTrue(Files.isRegularFile(root.resolve("spark108/models/config.json5")));
        assertFalse(Files.exists(root.resolve("spark108/models/config.json")));
    }

    @Test
    public void existingJson5WinsOverCfgWithoutRecreatingJson() throws Exception {
        Path root = folder.getRoot().toPath();
        Path dir = Files.createDirectories(root.resolve("spark108/models"));
        Files.write(root.resolve("spark108models.cfg"), CFG);
        byte[] current = "// Сохранить\n{disableCrafting:false,}".getBytes(StandardCharsets.UTF_8);
        Path file = Files.write(dir.resolve("config.json5"), current);
        register(root);
        assertTrue(ModelsConfig.craftingEnabled());
        assertArrayEquals(current, Files.readAllBytes(file));
        assertFalse(Files.exists(dir.resolve("config.json")));
    }

    @Test
    public void coreMigratesJsonBeforeConsideringCfg() throws Exception {
        Path root = folder.getRoot().toPath();
        Path dir = Files.createDirectories(root.resolve("spark108/models"));
        Files.write(root.resolve("spark108models.cfg"), CFG);
        byte[] original = "{\"disableCrafting\":false,\"extra\":42}".getBytes(StandardCharsets.UTF_8);
        Path json = Files.write(dir.resolve("config.json"), original);
        register(root);
        assertTrue(ModelsConfig.craftingEnabled());
        assertArrayEquals(original, Files.readAllBytes(json));
        String result = new String(Files.readAllBytes(dir.resolve("config.json5")), StandardCharsets.UTF_8);
        assertEquals(42, ConfigManager.parseJson5(result).get("extra").getAsInt());
    }
}

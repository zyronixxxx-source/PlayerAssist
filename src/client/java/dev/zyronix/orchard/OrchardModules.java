package dev.zyronix.orchard;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Properties;

import net.minecraft.client.Minecraft;

/**
 * Reconstructed Orchard module catalogue and persistent enable-state storage.
 * Module names/categories are recovered from the reference JAR; this class does
 * not pretend that unrecovered combat/movement behaviours are implemented.
 */
public final class OrchardModules {
    public enum Category { COMBAT, MOVEMENT, PLAYER, VISUAL, MISC }

    public static final class Module {
        private final String name;
        private final Category category;
        private boolean enabled;

        private Module(String name, Category category) {
            this.name = name;
            this.category = category;
        }
        public String name() { return name; }
        public Category category() { return category; }
        public boolean enabled() { return enabled; }
        public void toggle() { setEnabled(!enabled); }
        public void setEnabled(boolean value) {
            if (enabled == value) return;
            enabled = value;
            save();
        }
    }

    private static final List<Module> MODULES = new ArrayList<>();
    private static boolean registered;
    private static Path configPath;

    private OrchardModules() {}

    public static void registerDefaults() {
        if (registered) return;
        registered = true;
        add(Category.COMBAT, "Aim Optimizer");
        add(Category.COMBAT, "Aim Assist");
        add(Category.COMBAT, "Auto Hit");
        add(Category.COMBAT, "Mace Targeting");
        add(Category.COMBAT, "Auto Web");
        add(Category.MOVEMENT, "Keep Sprint");
        add(Category.MOVEMENT, "Sneak Speed");
        add(Category.MOVEMENT, "Edge Assist");
        add(Category.MOVEMENT, "Movement Correction");
        add(Category.MOVEMENT, "Firework Move Fix");
        add(Category.PLAYER, "Nick Switcher");
        add(Category.PLAYER, "Fake Client");
        add(Category.VISUAL, "Visual Switch");
        add(Category.VISUAL, "Streamer Mode");
        add(Category.VISUAL, "Hide Other Players");
        add(Category.VISUAL, "Hide Nametags");
        add(Category.VISUAL, "Hide Own Name");
        add(Category.MISC, "Inventory Presets");
        configPath = Minecraft.getInstance().gameDirectory.toPath()
            .resolve("config").resolve("orchard").resolve("modules.properties");
        load();
    }

    private static void add(Category category, String name) {
        MODULES.add(new Module(name, category));
    }

    public static List<Module> all() {
        return Collections.unmodifiableList(MODULES);
    }

    public static List<Module> byCategory(Category category) {
        return MODULES.stream().filter(m -> m.category() == category).toList();
    }

    public static Module find(String name) {
        return MODULES.stream().filter(m -> m.name().equalsIgnoreCase(name)).findFirst().orElse(null);
    }

    public static synchronized void load() {
        if (configPath == null || !Files.isRegularFile(configPath)) return;
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(configPath)) {
            properties.load(input);
            for (Module module : MODULES) {
                module.enabled = Boolean.parseBoolean(properties.getProperty(key(module), "false"));
            }
        } catch (IOException exception) {
            System.err.println("[Orchard] Could not load module settings: " + exception.getMessage());
        }
    }

    public static synchronized void save() {
        if (configPath == null) return;
        Properties properties = new Properties();
        for (Module module : MODULES) properties.setProperty(key(module), Boolean.toString(module.enabled));
        try {
            Files.createDirectories(configPath.getParent());
            try (OutputStream output = Files.newOutputStream(configPath)) {
                properties.store(output, "Orchard Client module states");
            }
        } catch (IOException exception) {
            System.err.println("[Orchard] Could not save module settings: " + exception.getMessage());
        }
    }

    private static String key(Module module) {
        return module.category().name().toLowerCase() + "." +
            module.name().toLowerCase().replace(' ', '_');
    }
}

package dev.zyronix.orchard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Reconstructed module catalogue. Names are recovered from the reference JAR;
 * behavioural implementations are added separately as their original logic is decoded.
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
        public void toggle() { enabled = !enabled; }
        public void setEnabled(boolean value) { enabled = value; }
    }

    private static final List<Module> MODULES = new ArrayList<>();
    private static boolean registered;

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
}

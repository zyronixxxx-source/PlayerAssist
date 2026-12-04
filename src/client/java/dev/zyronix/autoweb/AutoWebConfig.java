package dev.zyronix.autoweb;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.minecraft.client.Minecraft;

public final class AutoWebConfig {
    public enum Placement { FEET, HEAD }
    public enum Rotation { VISIBLE, SILENT }
    public static boolean enabled = true;
    public static int toggleKey = 71;
    public static Placement placement = Placement.FEET;
    // Kept for backwards config compatibility. Silent rotation is no longer used.
    public static Rotation rotation = Rotation.VISIBLE;
    public static boolean visibleAim = true;
    public static int rotationSpeed = 18;
    public static boolean smoothRotation = true;
    public static boolean restorePreviousView = true;
    public static int delayTicks = 0;
    public static int range = 4;
    private static Path path;
    private AutoWebConfig() {}

    public static void load() {
        path = Minecraft.getInstance().gameDirectory.toPath().resolve("config/autoweb.properties");
        if (!Files.exists(path)) { save(); return; }
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            p.load(in);
            enabled = Boolean.parseBoolean(p.getProperty("enabled", "true"));
            toggleKey = Math.max(-1, Math.min(348, Integer.parseInt(p.getProperty("toggleKey", "71"))));
            placement = enumValue(Placement.class, p.getProperty("placement"), Placement.FEET);
            rotation = Rotation.VISIBLE;
            visibleAim = Boolean.parseBoolean(p.getProperty("visibleAim", "true"));
            rotationSpeed = Math.max(1, Math.min(180, Integer.parseInt(p.getProperty("rotationSpeed", "18"))));
            smoothRotation = Boolean.parseBoolean(p.getProperty("smoothRotation", "true"));
            restorePreviousView = Boolean.parseBoolean(p.getProperty("restorePreviousView", "true"));
            delayTicks = Math.max(0, Math.min(3, Integer.parseInt(p.getProperty("delayTicks", "0"))));
            range = Math.max(2, Math.min(6, Integer.parseInt(p.getProperty("range", "4"))));
        } catch (Exception e) { System.err.println("[AutoWeb] Config load failed: " + e.getMessage()); }
    }
    private static <T extends Enum<T>> T enumValue(Class<T> type, String value, T fallback) {
        try { return Enum.valueOf(type, value); } catch (Exception ignored) { return fallback; }
    }
    public static void save() {
        if (path == null) path = Minecraft.getInstance().gameDirectory.toPath().resolve("config/autoweb.properties");
        Properties p = new Properties();
        p.setProperty("enabled", Boolean.toString(enabled));
        p.setProperty("toggleKey", Integer.toString(toggleKey));
        p.setProperty("placement", placement.name());
        p.setProperty("rotation", "VISIBLE");
        p.setProperty("visibleAim", Boolean.toString(visibleAim));
        p.setProperty("rotationSpeed", Integer.toString(rotationSpeed));
        p.setProperty("smoothRotation", Boolean.toString(smoothRotation));
        p.setProperty("restorePreviousView", Boolean.toString(restorePreviousView));
        p.setProperty("delayTicks", Integer.toString(delayTicks));
        p.setProperty("range", Integer.toString(range));
        try {
            Files.createDirectories(path.getParent());
            try (OutputStream out = Files.newOutputStream(path)) { p.store(out, "AutoWeb settings"); }
        } catch (IOException e) { System.err.println("[AutoWeb] Config save failed: " + e.getMessage()); }
    }
}

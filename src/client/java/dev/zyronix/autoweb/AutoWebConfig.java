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
    public static int rotationSpeed = 45;
    public static boolean smoothRotation = true;
    public static boolean restorePreviousView = true;
    public static int delayTicks = 0;
    public static int range = 4;
    public static boolean smartWebPlacement = true;
    public static boolean headWebPriority = true;
    public static boolean feetWebFallback = true;
    public static boolean headWebDetection = true;
    public static boolean wallAwarePlacement = true;
    public static boolean waterDetection = true;
    public static boolean invalidPlacementProtection = true;
    public static boolean alternativePositionSearch = false;
    public static boolean existingCobwebDetection = true;
    public static boolean alreadyTrappedTargetProtection = true;
    private static Path path;
    private AutoWebConfig() {}

    public static void load() {
        path = Minecraft.getInstance().gameDirectory.toPath().resolve("config/autoweb.properties");
        if (!Files.exists(path)) { save(); return; }
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            p.load(in);
            enabled = Boolean.parseBoolean(p.getProperty("enabled", "true"));
            toggleKey = clamp(parse(p, "toggleKey", "71"), -1, 348);
            placement = enumValue(Placement.class, p.getProperty("placement"), Placement.FEET);
            rotation = Rotation.VISIBLE;
            visibleAim = Boolean.parseBoolean(p.getProperty("visibleAim", "true"));
            rotationSpeed = clamp(parse(p, "rotationSpeed", "45"), 1, 45);
            smoothRotation = Boolean.parseBoolean(p.getProperty("smoothRotation", "true"));
            restorePreviousView = Boolean.parseBoolean(p.getProperty("restorePreviousView", "true"));
            delayTicks = clamp(parse(p, "delayTicks", "0"), 0, 3);
            range = clamp(parse(p, "range", "4"), 2, 6);
            smartWebPlacement = Boolean.parseBoolean(p.getProperty("smartWebPlacement", "true"));
            headWebPriority = Boolean.parseBoolean(p.getProperty("headWebPriority", "true"));
            feetWebFallback = Boolean.parseBoolean(p.getProperty("feetWebFallback", "true"));
            headWebDetection = Boolean.parseBoolean(p.getProperty("headWebDetection", "true"));
            wallAwarePlacement = Boolean.parseBoolean(p.getProperty("wallAwarePlacement", "true"));
            waterDetection = Boolean.parseBoolean(p.getProperty("waterDetection", "true"));
            invalidPlacementProtection = Boolean.parseBoolean(p.getProperty("invalidPlacementProtection", "true"));
            alternativePositionSearch = Boolean.parseBoolean(p.getProperty("alternativePositionSearch", "false"));
            existingCobwebDetection = Boolean.parseBoolean(p.getProperty("existingCobwebDetection", "true"));
            alreadyTrappedTargetProtection = Boolean.parseBoolean(p.getProperty("alreadyTrappedTargetProtection", "true"));
        } catch (Exception e) { System.err.println("[AutoWeb] Config load failed: " + e.getMessage()); }
    }
    private static int parse(Properties p, String key, String fallback) {
        try { return Integer.parseInt(p.getProperty(key, fallback)); }
        catch (NumberFormatException ignored) { return Integer.parseInt(fallback); }
    }
    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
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
        p.setProperty("smartWebPlacement", Boolean.toString(smartWebPlacement));
        p.setProperty("headWebPriority", Boolean.toString(headWebPriority));
        p.setProperty("feetWebFallback", Boolean.toString(feetWebFallback));
        p.setProperty("headWebDetection", Boolean.toString(headWebDetection));
        p.setProperty("wallAwarePlacement", Boolean.toString(wallAwarePlacement));
        p.setProperty("waterDetection", Boolean.toString(waterDetection));
        p.setProperty("invalidPlacementProtection", Boolean.toString(invalidPlacementProtection));
        p.setProperty("alternativePositionSearch", Boolean.toString(alternativePositionSearch));
        p.setProperty("existingCobwebDetection", Boolean.toString(existingCobwebDetection));
        p.setProperty("alreadyTrappedTargetProtection", Boolean.toString(alreadyTrappedTargetProtection));
        try {
            Files.createDirectories(path.getParent());
            try (OutputStream out = Files.newOutputStream(path)) { p.store(out, "AutoWeb settings"); }
        } catch (IOException e) { System.err.println("[AutoWeb] Config save failed: " + e.getMessage()); }
    }
}

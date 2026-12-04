package dev.zyronix.autoweb;

import java.io.*;
import java.nio.file.*;
import java.util.Properties;
import net.minecraft.client.Minecraft;

public final class ShieldBreakerConfig {
    public static boolean enabled = false;
    public static int toggleKey = 66;
    public static boolean instantDetection = true;
    public static boolean flickDetection = true;
    public static boolean autoAxeSwitch = true;
    public static boolean visibleSlotSwitching = true;
    public static boolean autoAttack = true;
    public static float targetRange = 4.5f;
    public static int sensitivity = 5;
    public static int delayMs = 0;
    public static boolean diagnostics = false;
    public static long lastDetectionMs = 0;
    public static long lastAxeSelectionMs = 0;
    public static long lastEligibilityMs = 0;
    public static long lastAttackExecutionMs = 0;
    public static long lastConfirmationMs = 0;
    public static String lastDelayReason = "No recent activation";
    public static boolean restorePreviousWeapon = true;
    public static boolean breakConfirmation = true;
    public static boolean notifications = true;
    private static Path path;
    private ShieldBreakerConfig() {}

    public static void load() {
        path = Minecraft.getInstance().gameDirectory.toPath().resolve("config/molefight-shieldbreaker.properties");
        if (!Files.exists(path)) { save(); return; }
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            p.load(in);
            enabled = Boolean.parseBoolean(p.getProperty("enabled", "false"));
            toggleKey = clamp(parse(p, "toggleKey", 66), -1, 348);
            instantDetection = Boolean.parseBoolean(p.getProperty("instantDetection", "true"));
            flickDetection = Boolean.parseBoolean(p.getProperty("flickDetection", "true"));
            autoAxeSwitch = Boolean.parseBoolean(p.getProperty("autoAxeSwitch", "true"));
            visibleSlotSwitching = Boolean.parseBoolean(p.getProperty("visibleSlotSwitching", "true"));
            autoAttack = Boolean.parseBoolean(p.getProperty("autoAttack", "true"));
            targetRange = Math.max(2.0f, Math.min(6.0f, parseFloat(p, "targetRange", 4.5f)));
            sensitivity = clamp(parse(p, "sensitivity", 5), 1, 10);
            delayMs = clamp(parse(p, "delayMs", 0), 0, 250);
            diagnostics = Boolean.parseBoolean(p.getProperty("diagnostics", "false"));
            restorePreviousWeapon = Boolean.parseBoolean(p.getProperty("restorePreviousWeapon", "true"));
            breakConfirmation = Boolean.parseBoolean(p.getProperty("breakConfirmation", "true"));
            notifications = Boolean.parseBoolean(p.getProperty("notifications", "true"));
        } catch (Exception e) { System.err.println("[MoleFight] ShieldBreaker config load failed: " + e.getMessage()); }
    }
    private static int parse(Properties p, String k, int d) { try { return Integer.parseInt(p.getProperty(k, Integer.toString(d))); } catch (Exception e) { return d; } }
    private static float parseFloat(Properties p, String k, float d) { try { return Float.parseFloat(p.getProperty(k, Float.toString(d))); } catch (Exception e) { return d; } }
    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
    public static void save() {
        if (path == null) path = Minecraft.getInstance().gameDirectory.toPath().resolve("config/molefight-shieldbreaker.properties");
        Properties p = new Properties();
        p.setProperty("enabled", Boolean.toString(enabled)); p.setProperty("toggleKey", Integer.toString(toggleKey));
        p.setProperty("instantDetection", Boolean.toString(instantDetection)); p.setProperty("flickDetection", Boolean.toString(flickDetection));
        p.setProperty("autoAxeSwitch", Boolean.toString(autoAxeSwitch)); p.setProperty("visibleSlotSwitching", Boolean.toString(visibleSlotSwitching));
        p.setProperty("autoAttack", Boolean.toString(autoAttack)); p.setProperty("targetRange", Float.toString(targetRange));
        p.setProperty("sensitivity", Integer.toString(sensitivity));
        p.setProperty("delayMs", Integer.toString(delayMs));
        p.setProperty("diagnostics", Boolean.toString(diagnostics)); p.setProperty("restorePreviousWeapon", Boolean.toString(restorePreviousWeapon));
        p.setProperty("breakConfirmation", Boolean.toString(breakConfirmation)); p.setProperty("notifications", Boolean.toString(notifications));
        try { Files.createDirectories(path.getParent()); try (OutputStream out = Files.newOutputStream(path)) { p.store(out, "MOLEFIGHT Instant Shield Breaker"); } }
        catch (IOException e) { System.err.println("[MoleFight] ShieldBreaker config save failed: " + e.getMessage()); }
    }
}

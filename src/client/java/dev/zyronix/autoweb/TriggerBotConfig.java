package dev.zyronix.autoweb;

import java.io.*;
import java.nio.file.*;
import java.util.Properties;
import net.minecraft.client.Minecraft;

public final class TriggerBotConfig {
    public enum Mode { HYBRID, CRITICAL, COMBO }
    public static boolean enabled = false;
    public static int toggleKey = 82;
    public static Mode mode = Mode.HYBRID;
    public static boolean criticalPriority = true;
    public static boolean comboOptimization = true;
    public static boolean autoJump = false;
    public static boolean targetPlayersOnly = true;
    public static float range = 3.5f;
    public static int attackCooldownPercent = 100;
    public static int criticalCooldownPercent = 100;
    private static Path path;
    private TriggerBotConfig() {}
    public static void load() {
        path = Minecraft.getInstance().gameDirectory.toPath().resolve("config/molefight-triggerbot.properties");
        if (!Files.exists(path)) { save(); return; }
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            p.load(in);
            enabled = Boolean.parseBoolean(p.getProperty("enabled", "false"));
            toggleKey = parse(p, "toggleKey", 82);
            mode = parseMode(p.getProperty("mode", "HYBRID"));
            criticalPriority = Boolean.parseBoolean(p.getProperty("criticalPriority", "true"));
            comboOptimization = Boolean.parseBoolean(p.getProperty("comboOptimization", "true"));
            autoJump = Boolean.parseBoolean(p.getProperty("autoJump", "false"));
            targetPlayersOnly = Boolean.parseBoolean(p.getProperty("targetPlayersOnly", "true"));
            range = Math.max(2.0f, Math.min(6.0f, parseFloat(p, "range", 3.5f)));
            attackCooldownPercent = Math.max(1, Math.min(100, parse(p, "attackCooldownPercent", 100)));
            criticalCooldownPercent = Math.max(1, Math.min(100, parse(p, "criticalCooldownPercent", 100)));
        } catch (Exception e) { System.err.println("[MoleFight] TriggerBot config load failed: " + e.getMessage()); }
    }
    private static int parse(Properties p, String k, int d) { try { return Integer.parseInt(p.getProperty(k, Integer.toString(d))); } catch (Exception e) { return d; } }
    private static float parseFloat(Properties p, String k, float d) { try { return Float.parseFloat(p.getProperty(k, Float.toString(d))); } catch (Exception e) { return d; } }
    private static Mode parseMode(String s) { try { return Mode.valueOf(s); } catch (Exception e) { return Mode.HYBRID; } }
    public static void save() {
        if (path == null) path = Minecraft.getInstance().gameDirectory.toPath().resolve("config/molefight-triggerbot.properties");
        Properties p = new Properties();
        p.setProperty("enabled", Boolean.toString(enabled)); p.setProperty("toggleKey", Integer.toString(toggleKey));
        p.setProperty("mode", mode.name()); p.setProperty("criticalPriority", Boolean.toString(criticalPriority));
        p.setProperty("comboOptimization", Boolean.toString(comboOptimization)); p.setProperty("autoJump", Boolean.toString(autoJump));
        p.setProperty("targetPlayersOnly", Boolean.toString(targetPlayersOnly)); p.setProperty("range", Float.toString(range));
        p.setProperty("attackCooldownPercent", Integer.toString(attackCooldownPercent));
        p.setProperty("criticalCooldownPercent", Integer.toString(criticalCooldownPercent));
        try { Files.createDirectories(path.getParent()); try (OutputStream out = Files.newOutputStream(path)) { p.store(out, "MOLEFIGHT Hybrid TriggerBot"); } }
        catch (IOException e) { System.err.println("[MoleFight] TriggerBot config save failed: " + e.getMessage()); }
    }
}
package dev.zyronix.autoweb;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.minecraft.client.Minecraft;

public final class MoleFightConfig {
    public static boolean enabled = true;
    public static int toggleKey = 72; // H
    public static int rotationSpeed = 30;
    public static int predictionMs = 100;
    public static int placementDelay = 0;
    public static boolean restoreSlot = true;
    private static Path path;
    private MoleFightConfig() {}

    public static void load() {
        path = Minecraft.getInstance().gameDirectory.toPath().resolve("config/hitweb.properties");
        if (!Files.exists(path)) { save(); return; }
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            p.load(in);
            enabled = Boolean.parseBoolean(p.getProperty("enabled", "true"));
            toggleKey = clamp(parse(p, "toggleKey", "72"), 1, 348);
            rotationSpeed = clamp(parse(p, "rotationSpeed", "30"), 1, 180);
            predictionMs = clamp(parse(p, "predictionMs", "100"), 0, 500);
            placementDelay = clamp(parse(p, "placementDelay", "0"), 0, 5);
            restoreSlot = Boolean.parseBoolean(p.getProperty("restoreSlot", "true"));
        } catch (Exception e) { System.err.println("[HitWeb] Config load failed: " + e.getMessage()); }
    }
    private static int parse(Properties p, String k, String d) {
        try { return Integer.parseInt(p.getProperty(k, d)); } catch (Exception e) { return Integer.parseInt(d); }
    }
    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
    public static void save() {
        if (path == null) path = Minecraft.getInstance().gameDirectory.toPath().resolve("config/hitweb.properties");
        Properties p = new Properties();
        p.setProperty("enabled", Boolean.toString(enabled));
        p.setProperty("toggleKey", Integer.toString(toggleKey));
        p.setProperty("rotationSpeed", Integer.toString(rotationSpeed));
        p.setProperty("predictionMs", Integer.toString(predictionMs));
        p.setProperty("placementDelay", Integer.toString(placementDelay));
        p.setProperty("restoreSlot", Boolean.toString(restoreSlot));
        try {
            Files.createDirectories(path.getParent());
            try (OutputStream out = Files.newOutputStream(path)) { p.store(out, "MoleFight Plate + Cobweb settings"); }
        } catch (IOException e) { System.err.println("[HitWeb] Config save failed: " + e.getMessage()); }
    }
}

package com.webmaster.module;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Holds modules and persists their state to config/webmaster.json. */
public final class ModuleManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final List<Module> modules = new ArrayList<>();
    private final Path file = FabricLoader.getInstance().getConfigDir().resolve("webmaster.json");

    public void register(Module module) { modules.add(module); }

    public List<Module> modules() { return modules; }

    public void load() {
        if (!Files.exists(file)) return;
        try {
            JsonObject root = GSON.fromJson(Files.readString(file), JsonObject.class);
            if (root == null) return;
            for (Module m : modules) {
                JsonObject o = root.getAsJsonObject(m.name);
                if (o == null) continue;
                if (o.has("enabled")) m.setEnabled(o.get("enabled").getAsBoolean());
                for (Setting s : m.settings) {
                    if (!o.has(s.id)) continue;
                    if (s instanceof Setting.Toggle t) t.value = o.get(s.id).getAsBoolean();
                    if (s instanceof Setting.Slider n) n.set(o.get(s.id).getAsDouble());
                }
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("[WebMaster] Could not read config: " + e);
        }
    }

    public void save() {
        JsonObject root = new JsonObject();
        for (Module m : modules) {
            JsonObject o = new JsonObject();
            o.addProperty("enabled", m.isEnabled());
            for (Setting s : m.settings) {
                if (s instanceof Setting.Toggle t) o.addProperty(s.id, t.value);
                if (s instanceof Setting.Slider n) o.addProperty(s.id, n.get());
            }
            root.add(m.name, o);
        }
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(root));
        } catch (IOException e) {
            System.err.println("[WebMaster] Could not save config: " + e);
        }
    }
}

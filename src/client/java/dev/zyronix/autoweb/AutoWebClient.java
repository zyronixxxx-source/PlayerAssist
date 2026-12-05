package dev.zyronix.autoweb;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** Registers only MOLEFIGHT's two supported combat modules. */
public final class AutoWebClient implements ClientModInitializer {
    private static KeyMapping menuKey;
    private static KeyMapping hitWebToggle;
    private static KeyMapping plateWebToggle;

    public static void setHitWebEnabled(boolean enabled) {
        AutoWebConfig.enabled = enabled;
        if (enabled) MoleFightConfig.enabled = false;
        AutoWebConfig.save();
        MoleFightConfig.save();
    }

    public static void setPlateWebEnabled(boolean enabled) {
        MoleFightConfig.enabled = enabled;
        if (enabled) AutoWebConfig.enabled = false;
        MoleFightConfig.save();
        AutoWebConfig.save();
    }

    public static void syncKeyMappings() {
        if (hitWebToggle != null) hitWebToggle.setKey(InputConstants.Type.KEYSYM.getOrCreate(AutoWebConfig.toggleKey));
        if (plateWebToggle != null) plateWebToggle.setKey(InputConstants.Type.KEYSYM.getOrCreate(MoleFightConfig.toggleKey));
        KeyMapping.resetMapping();
    }

    @Override
    public void onInitializeClient() {
        AutoWebConfig.load();
        MoleFightConfig.load();

        // Old installations may have both flags saved as ON. Resolve safely:
        // HitWeb keeps priority on first launch; enabling PlateWeb later switches modes.
        if (AutoWebConfig.enabled && MoleFightConfig.enabled) {
            MoleFightConfig.enabled = false;
            MoleFightConfig.save();
        }

        AutoWebEngine.register();
        MoleFightEngine.register();
        menuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.molefight.menu", InputConstants.Type.KEYSYM, InputConstants.KEY_F4, KeyMapping.Category.MISC));
        hitWebToggle = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.molefight.hitweb", InputConstants.Type.KEYSYM, AutoWebConfig.toggleKey, KeyMapping.Category.MISC));
        plateWebToggle = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.molefight.plateweb", InputConstants.Type.KEYSYM, MoleFightConfig.toggleKey, KeyMapping.Category.MISC));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.consumeClick()) {
                client.gui.setScreen(client.gui.screen() instanceof MoleFightScreen ? null : new MoleFightScreen());
            }
            while (hitWebToggle.consumeClick()) setHitWebEnabled(!AutoWebConfig.enabled);
            while (plateWebToggle.consumeClick()) setPlateWebEnabled(!MoleFightConfig.enabled);
        });
        System.out.println("[MOLEFIGHT] Loaded: Auto HitWeb + Auto PlateWeb. F4 opens the menu.");
    }
}

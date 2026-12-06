package dev.zyronix.autoweb;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;

/** Registers only MOLEFIGHT's two supported combat modules. */
public final class AutoWebClient implements ClientModInitializer {
    private static KeyMapping menuKey;
    private static KeyMapping hitWebToggle;
    private static KeyMapping plateWebToggle;

    /** Both engines share one master enable; inventory selects which engine may run. */
    private static void setCombatEnabled(boolean enabled) {
        AutoWebConfig.enabled = enabled;
        MoleFightConfig.enabled = enabled;
        AutoWebConfig.save();
        MoleFightConfig.save();
    }

    public static void setHitWebEnabled(boolean enabled) {
        setCombatEnabled(enabled);
    }

    public static void setPlateWebEnabled(boolean enabled) {
        setCombatEnabled(enabled);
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

        // Treat either legacy module toggle as the shared combat master switch.
        boolean combatEnabled = AutoWebConfig.enabled || MoleFightConfig.enabled;
        AutoWebConfig.enabled = combatEnabled;
        MoleFightConfig.enabled = combatEnabled;
        AutoWebConfig.save();
        MoleFightConfig.save();

        AutoWebEngine.register();
        MoleFightEngine.register();
        CombatModeController.register();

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
            while (hitWebToggle.consumeClick()) setCombatEnabled(!CombatModeController.isEnabled());
            while (plateWebToggle.consumeClick()) setCombatEnabled(!CombatModeController.isEnabled());
        });
        System.out.println("[MOLEFIGHT] Loaded: inventory-selected Auto HitWeb + Auto PlateWeb. F4 opens the menu.");
    }
}

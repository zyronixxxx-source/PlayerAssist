package dev.zyronix.autoweb;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public final class AutoWebClient implements ClientModInitializer {
    private static KeyMapping menuKey;
    @Override public void onInitializeClient() {
        AutoWebConfig.load();
        AutoWebEngine.register();
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.autoweb.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F4, KeyMapping.Category.MISC));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.consumeClick()) client.setScreen(client.screen instanceof ConfigScreen ? null : new ConfigScreen());
        });
        System.out.println("[AutoWeb] Loaded. Press F4 for settings.");
    }

    private static final class ConfigScreen extends Screen {
        ConfigScreen() { super(Component.literal("AutoWeb Settings")); }
        @Override public void render(GuiGraphics g, int mx, int my, float delta) {
            int x = width / 2 - 125, y = height / 2 - 75;
            g.fill(0, 0, width, height, 0xB9000000);
            g.fill(x, y, x + 250, y + 150, 0xFF171D29);
            g.fill(x, y, x + 250, y + 22, 0xFF31445D);
            g.drawString(font, "AUTOWEB SETTINGS", x + 10, y + 7, 0xFFFFFFFF, false);
            g.drawString(font, "Placement: " + AutoWebConfig.placement + "  [click]", x + 12, y + 38, 0xFFE8EDF5, false);
            g.drawString(font, "Rotation: " + AutoWebConfig.rotation + "  [click]", x + 12, y + 61, 0xFFE8EDF5, false);
            g.drawString(font, "Delay: " + AutoWebConfig.delayTicks + " ticks  [click]", x + 12, y + 84, 0xFFE8EDF5, false);
            g.drawString(font, "Range: " + AutoWebConfig.range + " blocks  [click]", x + 12, y + 107, 0xFFE8EDF5, false);
            g.drawString(font, "F4 / Esc: close", x + 12, y + 132, 0xFF9EACBF, false);
        }
        @Override public boolean mouseClicked(double mx, double my, int button) {
            if (button == 0) {
                int x = width / 2 - 125, y = height / 2 - 75;
                if (mx >= x + 8 && mx <= x + 242) {
                    if (my >= y + 31 && my < y + 54)
                        AutoWebConfig.placement = AutoWebConfig.placement == AutoWebConfig.Placement.FEET ? AutoWebConfig.Placement.HEAD : AutoWebConfig.Placement.FEET;
                    else if (my >= y + 54 && my < y + 77)
                        AutoWebConfig.rotation = AutoWebConfig.rotation == AutoWebConfig.Rotation.VISIBLE ? AutoWebConfig.Rotation.SILENT : AutoWebConfig.Rotation.VISIBLE;
                    else if (my >= y + 77 && my < y + 100) AutoWebConfig.delayTicks = (AutoWebConfig.delayTicks + 1) % 4;
                    else if (my >= y + 100 && my < y + 123) AutoWebConfig.range = AutoWebConfig.range >= 6 ? 2 : AutoWebConfig.range + 1;
                    AutoWebConfig.save();
                    return true;
                }
            }
            return super.mouseClicked(mx, my, button);
        }
        @Override public boolean isPauseScreen() { return false; }
    }
}

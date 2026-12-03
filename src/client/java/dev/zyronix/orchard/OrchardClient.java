package dev.zyronix.orchard;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;

public final class OrchardClient implements ClientModInitializer {
    private static KeyMapping openMenu;

    @Override
    public void onInitializeClient() {
        OrchardModules.registerDefaults();
        openMenu = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.orchard.open_menu", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_RIGHT_SHIFT, KeyMapping.Category.MISC
        ));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openMenu.consumeClick()) {
                if (client.screen instanceof OrchardScreen) client.setScreen(null);
                else if (client.player != null) client.setScreen(new OrchardScreen());
            }
        });
        System.out.println("[Orchard] reconstructed client loaded; Right Shift opens the menu.");
    }

    private static final class OrchardScreen extends Screen {
        private OrchardScreen() { super(Component.literal("Orchard Client")); }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
            g.fill(0, 0, this.width, this.height, 0xB8101218);
            int left = this.width / 2 - 150;
            int top = this.height / 2 - 115;
            g.fill(left, top, left + 300, top + 230, 0xF0181D27);
            g.fill(left, top, left + 300, top + 28, 0xFF26364A);
            g.drawString(this.font, "ORCHARD", left + 12, top + 10, 0xFFFFFFFF, false);
            g.drawString(this.font, "26.2 RECONSTRUCTION", left + 205, top + 10, 0xFFB7C7D8, false);
            int y = top + 42;
            for (OrchardModules.Module module : OrchardModules.all()) {
                int color = module.enabled() ? 0xFF8BE0AE : 0xFFB9C1CC;
                g.fill(left + 10, y - 4, left + 290, y + 17,
                    module.enabled() ? 0xFF253B35 : 0xFF222A35);
                g.drawString(this.font, module.name(), left + 18, y + 2, color, false);
                g.drawString(this.font, module.enabled() ? "ON" : "OFF",
                    left + 258, y + 2, color, false);
                y += 25;
            }
            g.drawString(this.font, "Click a module to toggle  •  Right Shift / Esc to close",
                left + 12, top + 210, 0xFF9AA9B9, false);
            super.render(g, mouseX, mouseY, delta);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button == 0) {
                int left = this.width / 2 - 150;
                int top = this.height / 2 - 115;
                int index = ((int) mouseY - (top + 38)) / 25;
                if (mouseX >= left + 8 && mouseX <= left + 292 && index >= 0 &&
                    index < OrchardModules.all().size()) {
                    OrchardModules.all().get(index).toggle();
                    return true;
                }
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }

        @Override
        public boolean isPauseScreen() { return false; }
    }
}

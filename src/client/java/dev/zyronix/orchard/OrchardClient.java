package dev.zyronix.orchard;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;

public final class OrchardClient implements ClientModInitializer {
    private static KeyMapping openMenu;

    @Override
    public void onInitializeClient() {
        OrchardModules.registerDefaults();
        OrchardMovement.register();
        OrchardAutoWeb.register();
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
        private OrchardModules.Category selected = OrchardModules.Category.COMBAT;
        private OrchardScreen() { super(Component.literal("Orchard Client")); }

        private int left() { return this.width / 2 - 205; }
        private int top() { return this.height / 2 - 135; }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
            int x = left(), y = top();
            g.fill(0, 0, this.width, this.height, 0xB8101218);
            g.fill(x, y, x + 410, y + 270, 0xF0181D27);
            g.fill(x, y, x + 410, y + 32, 0xFF26364A);
            g.drawString(this.font, "ORCHARD", x + 14, y + 12, 0xFFFFFFFF, false);
            g.drawString(this.font, "CLIENT 1.7.5  •  MC 26.2 PORT", x + 245, y + 12, 0xFFB7C7D8, false);

            g.fill(x + 10, y + 42, x + 112, y + 258, 0xFF121720);
            OrchardModules.Category[] categories = OrchardModules.Category.values();
            for (int i = 0; i < categories.length; i++) {
                int cy = y + 52 + i * 34;
                boolean active = categories[i] == selected;
                g.fill(x + 16, cy - 5, x + 106, cy + 21, active ? 0xFF354B63 : 0xFF202936);
                g.drawString(this.font, title(categories[i]), x + 24, cy + 3,
                    active ? 0xFFFFFFFF : 0xFFB9C1CC, false);
            }

            g.drawString(this.font, title(selected) + " MODULES", x + 128, y + 47, 0xFFDCE7F2, false);
            int row = 0;
            for (OrchardModules.Module module : OrchardModules.byCategory(selected)) {
                int ry = y + 68 + row * 29;
                g.fill(x + 126, ry, x + 398, ry + 24,
                    module.enabled() ? 0xFF253B35 : 0xFF222A35);
                g.drawString(this.font, module.name(), x + 136, ry + 8,
                    module.enabled() ? 0xFF8BE0AE : 0xFFE0E5EB, false);
                g.drawString(this.font, module.enabled() ? "ON" : "OFF", x + 365, ry + 8,
                    module.enabled() ? 0xFF8BE0AE : 0xFF9AA9B9, false);
                row++;
            }
            g.drawString(this.font, "Click category to browse • Click module to toggle",
                x + 12, y + 248, 0xFF9AA9B9, false);
            g.drawString(this.font, "Right Shift / Esc: close", x + 278, y + 248, 0xFF9AA9B9, false);
            super.render(g, mouseX, mouseY, delta);
        }

        private static String title(OrchardModules.Category category) {
            String s = category.name().toLowerCase();
            return Character.toUpperCase(s.charAt(0)) + s.substring(1);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button == 0) {
                int x = left(), y = top();
                OrchardModules.Category[] categories = OrchardModules.Category.values();
                for (int i = 0; i < categories.length; i++) {
                    int cy = y + 52 + i * 34;
                    if (mouseX >= x + 16 && mouseX <= x + 106 && mouseY >= cy - 5 && mouseY <= cy + 21) {
                        selected = categories[i];
                        return true;
                    }
                }
                int row = 0;
                for (OrchardModules.Module module : OrchardModules.byCategory(selected)) {
                    int ry = y + 68 + row * 29;
                    if (mouseX >= x + 126 && mouseX <= x + 398 && mouseY >= ry && mouseY <= ry + 24) {
                        module.toggle();
                        return true;
                    }
                    row++;
                }
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }

        @Override
        public boolean isPauseScreen() { return false; }
    }
}

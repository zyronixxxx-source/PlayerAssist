package dev.zyronix.autoweb;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class AutoWebClient implements ClientModInitializer {
    private static KeyMapping menuKey;

    @Override
    public void onInitializeClient() {
        AutoWebConfig.load();
        AutoWebEngine.register();
        menuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.autoweb.menu",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_F4,
            KeyMapping.Category.MISC
        ));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.consumeClick()) {
                client.gui.setScreen(client.gui.screen() instanceof ConfigScreen ? null : new ConfigScreen());
            }
        });
        System.out.println("[AutoWeb] Loaded. Press F4 for settings.");
    }

    private static final class ConfigScreen extends Screen {
        private Button placementButton;
        private Button rotationButton;
        private Button delayButton;
        private Button rangeButton;

        ConfigScreen() {
            super(Component.literal("AutoWeb Settings"));
        }

        @Override
        protected void init() {
            int x = width / 2 - 110;
            int y = height / 2 - 65;
            placementButton = addRenderableWidget(Button.builder(placementLabel(), button -> {
                AutoWebConfig.placement = AutoWebConfig.placement == AutoWebConfig.Placement.FEET
                    ? AutoWebConfig.Placement.HEAD : AutoWebConfig.Placement.FEET;
                AutoWebConfig.save();
                updateLabels();
            }).bounds(x, y, 220, 20).build());

            rotationButton = addRenderableWidget(Button.builder(rotationLabel(), button -> {
                AutoWebConfig.rotation = AutoWebConfig.rotation == AutoWebConfig.Rotation.VISIBLE
                    ? AutoWebConfig.Rotation.SILENT : AutoWebConfig.Rotation.VISIBLE;
                AutoWebConfig.save();
                updateLabels();
            }).bounds(x, y + 25, 220, 20).build());

            delayButton = addRenderableWidget(Button.builder(delayLabel(), button -> {
                AutoWebConfig.delayTicks = (AutoWebConfig.delayTicks + 1) % 4;
                AutoWebConfig.save();
                updateLabels();
            }).bounds(x, y + 50, 220, 20).build());

            rangeButton = addRenderableWidget(Button.builder(rangeLabel(), button -> {
                AutoWebConfig.range = AutoWebConfig.range >= 6 ? 2 : AutoWebConfig.range + 1;
                AutoWebConfig.save();
                updateLabels();
            }).bounds(x, y + 75, 220, 20).build());

            addRenderableWidget(Button.builder(Component.literal("Done"), button -> onClose())
                .bounds(x, y + 105, 220, 20).build());
        }

        private static Component placementLabel() {
            return Component.literal("Placement: " + AutoWebConfig.placement);
        }

        private static Component rotationLabel() {
            return Component.literal("Rotation: " + AutoWebConfig.rotation);
        }

        private static Component delayLabel() {
            return Component.literal("Delay: " + AutoWebConfig.delayTicks + " ticks");
        }

        private static Component rangeLabel() {
            return Component.literal("Range: " + AutoWebConfig.range + " blocks");
        }

        private void updateLabels() {
            placementButton.setMessage(placementLabel());
            rotationButton.setMessage(rotationLabel());
            delayButton.setMessage(delayLabel());
            rangeButton.setMessage(rangeLabel());
        }

        @Override
        public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            super.extractRenderState(graphics, mouseX, mouseY, partialTick);
            graphics.text(font, "AUTOWEB SETTINGS", width / 2 - 55, height / 2 - 83, 0xFFFFFFFF, true);
        }

        @Override
        public void onClose() {
            minecraft.gui.setScreen(null);
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }
}

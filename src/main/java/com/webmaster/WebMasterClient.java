package com.webmaster;

import com.mojang.blaze3d.platform.InputConstants;
import com.webmaster.gui.ClickGuiScreen;
import com.webmaster.hitweb.HitWebModule;
import com.webmaster.module.ModuleManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import org.lwjgl.glfw.GLFW;

public final class WebMasterClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ModuleManager manager = new ModuleManager();
        HitWebModule hitWeb = new HitWebModule();
        manager.register(hitWeb);
        manager.load();

        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("webmaster", "main"));
        KeyMapping guiKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.webmaster.gui", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F4, category));

        KeyMapping hitWebKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.webmaster.hitweb", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F6, category));

        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            while (guiKey.consumeClick()) {
                // F3+F4 is the vanilla game mode switcher.
                boolean f3 = InputConstants.isKeyDown(client.getWindow(), GLFW.GLFW_KEY_F3);
                if (!f3 && client.gui.screen() == null) {
                    client.gui.setScreen(new ClickGuiScreen(manager, guiKey));
                }
            }
            while (hitWebKey.consumeClick()) {
                if (client.player == null || client.gui.screen() != null) continue;
                // F3+F6 belongs to the vanilla debug keys.
                if (InputConstants.isKeyDown(client.getWindow(), GLFW.GLFW_KEY_F3)) continue;
                hitWeb.setEnabled(!hitWeb.isEnabled());
                manager.save();
                client.player.sendOverlayMessage(
                        Component.literal("HitWeb: " + (hitWeb.isEnabled() ? "ON" : "OFF")));
            }
            hitWeb.tick(client);
        });

        LevelRenderEvents.END_MAIN.register(context -> hitWeb.frame(Minecraft.getInstance()));

        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            Minecraft client = Minecraft.getInstance();
            // Also fires on the integrated server; only react to our own client-side attack.
            if (level.isClientSide() && player == client.player) hitWeb.onAttack(client, entity);
            return InteractionResult.PASS;
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("webmaster", "status"), (g, delta) -> {
            Minecraft client = Minecraft.getInstance();
            String text = hitWeb.hudText();
            if (text != null && !client.gui.hud.isHidden()) g.text(client.font, text, 4, 4, 0xFFEDEDED, true);
        });
    }
}

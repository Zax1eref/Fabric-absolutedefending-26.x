package net.anas.absolutedefending.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.anas.absolutedefending.AbsoluteDefending;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;

public final class AbsoluteDefendingClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, layers, context) -> {
            if (renderer instanceof AvatarRenderer<?> players) {
                layers.register(new MutationLayer(players));
            }
        });
        HudElementRegistry.addLast(AbsoluteDefending.id("body"), new BodyMonitor());
        KeyMapping key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.absolute-defending.threats", InputConstants.KEY_H, KeyMapping.Category.GAMEPLAY));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (key.consumeClick() && client.player != null) {
                client.gui.setScreen(new ThreatScreen(key, client.player));
            }
        });
    }
}

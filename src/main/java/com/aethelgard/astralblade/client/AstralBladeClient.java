package com.aethelgard.astralblade.client;

import com.aethelgard.astralblade.AstralBladeMod;
import com.aethelgard.astralblade.network.CameraFxPayload;
import com.aethelgard.astralblade.network.RiftSummonPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public class AstralBladeClient implements ClientModInitializer {
    private static KeyMapping riftKey;

    @Override
    public void onInitializeClient() {
        riftKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.astralblade.rift_summon",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_V,
                KeyMapping.Category.COMBAT
        ));

        ClientPlayNetworking.registerGlobalReceiver(CameraFxPayload.TYPE, (payload, context) -> {
            context.client().execute(() ->
                    CameraFxState.trigger(payload.shakeIntensity(), payload.durationTicks(), payload.fovOffset()));
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            CameraFxState.tick();

            // Subtle camera shake punch when holding scene FX
            if (client.player != null && CameraFxState.getShakeIntensity() > 0.02F) {
                float s = CameraFxState.getShakeIntensity();
                float jYaw = (float) ((Math.random() - 0.5) * s * 2.4);
                float jPitch = (float) ((Math.random() - 0.5) * s * 2.0);
                client.player.setYRot(client.player.getYRot() + jYaw);
                client.player.setXRot(Math.clamp(client.player.getXRot() + jPitch, -89.0F, 89.0F));
            }

            while (riftKey.consumeClick()) {
                if (client.player != null && client.player.getMainHandItem().is(AstralBladeMod.ASTRAL_GREATSWORD)) {
                    ClientPlayNetworking.send(new RiftSummonPayload());
                }
            }
        });
    }
}

package com.aethelgard.astralblade.network;

import com.aethelgard.astralblade.AstralBladeMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record CameraFxPayload(float shakeIntensity, int durationTicks, float fovOffset) implements CustomPacketPayload {
    public static final Type<CameraFxPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(AstralBladeMod.MOD_ID, "camera_fx"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CameraFxPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, CameraFxPayload::shakeIntensity,
            ByteBufCodecs.VAR_INT, CameraFxPayload::durationTicks,
            ByteBufCodecs.FLOAT, CameraFxPayload::fovOffset,
            CameraFxPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

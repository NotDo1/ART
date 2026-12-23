package com.aethelgard.astralblade.network;

import com.aethelgard.astralblade.AstralBladeMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record RiftSummonPayload() implements CustomPacketPayload {
    public static final Type<RiftSummonPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(AstralBladeMod.MOD_ID, "rift_summon"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RiftSummonPayload> CODEC =
            StreamCodec.unit(new RiftSummonPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

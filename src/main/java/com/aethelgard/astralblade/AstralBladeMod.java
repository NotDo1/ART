package com.aethelgard.astralblade;

import com.aethelgard.astralblade.entity.SlashWaveEntity;
import com.aethelgard.astralblade.entity.SpaceRiftSwordEntity;
import com.aethelgard.astralblade.item.AstralGreatswordItem;
import com.aethelgard.astralblade.network.CameraFxPayload;
import com.aethelgard.astralblade.network.RiftSummonPayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class AstralBladeMod implements ModInitializer {
    public static final String MOD_ID = "astralblade";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static final Identifier GREATSWORD_ID = Identifier.fromNamespaceAndPath(MOD_ID, "astral_greatsword");
    public static final ResourceKey<Item> GREATSWORD_KEY = ResourceKey.create(Registries.ITEM, GREATSWORD_ID);

    public static final Item ASTRAL_GREATSWORD = Registry.register(
            BuiltInRegistries.ITEM,
            GREATSWORD_KEY,
            new AstralGreatswordItem(new Item.Properties()
                    .setId(GREATSWORD_KEY)
                    .stacksTo(1)
                    .rarity(Rarity.EPIC)
                    .fireResistant())
    );

    public static final ResourceKey<EntityType<?>> SLASH_WAVE_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MOD_ID, "slash_wave"));
    public static final EntityType<SlashWaveEntity> SLASH_WAVE_ENTITY = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            SLASH_WAVE_KEY,
            EntityType.Builder.<SlashWaveEntity>of(SlashWaveEntity::new, MobCategory.MISC)
                    .sized(2.6F, 1.0F)
                    .clientTrackingRange(64)
                    .updateInterval(1)
                    .build(SLASH_WAVE_KEY)
    );

    public static final ResourceKey<EntityType<?>> SPACE_RIFT_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MOD_ID, "space_rift_sword"));
    public static final EntityType<SpaceRiftSwordEntity> SPACE_RIFT_ENTITY = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            SPACE_RIFT_KEY,
            EntityType.Builder.<SpaceRiftSwordEntity>of(SpaceRiftSwordEntity::new, MobCategory.MISC)
                    .sized(3.2F, 10.0F)
                    .clientTrackingRange(128)
                    .updateInterval(1)
                    .build(SPACE_RIFT_KEY)
    );

    // Cooldown tracker for Ultimate Rift Summon (140 ticks = 7 seconds)
    private static final Map<UUID, Long> RIFT_COOLDOWNS = new HashMap<>();
    public static final long RIFT_COOLDOWN_TICKS = 140L;

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.playC2S().register(RiftSummonPayload.TYPE, RiftSummonPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(CameraFxPayload.TYPE, CameraFxPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(RiftSummonPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> handleRiftSummon(player));
        });

        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.COMBAT).register(entries -> {
            entries.accept(ASTRAL_GREATSWORD);
        });

        LOGGER.info("Astral Rift Blade initialized for Minecraft 26.2 Fabric!");
    }

    private static void handleRiftSummon(ServerPlayer player) {
        if (!player.getMainHandItem().is(ASTRAL_GREATSWORD)) {
            return;
        }
        ServerLevel level = player.level();
        long now = level.getGameTime();
        long readyAt = RIFT_COOLDOWNS.getOrDefault(player.getUUID(), 0L);
        if (now < readyAt) {
            player.playNotifySound(SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.7F, 1.4F);
            return;
        }
        RIFT_COOLDOWNS.put(player.getUUID(), now + RIFT_COOLDOWN_TICKS);

        // Raycast up to 24 blocks where the player is looking
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 end = eye.add(look.scale(24.0));
        HitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 target = hit.getType() == HitResult.Type.MISS ? eye.add(look.scale(14.0)) : hit.getLocation();

        SpaceRiftSwordEntity rift = new SpaceRiftSwordEntity(level, target, player);
        level.addFreshEntity(rift);

        // Send initial dramatic rift-open camera pulse to caster
        ServerPlayNetworking.send(player, new CameraFxPayload(0.55F, 14, -7.5F));
    }
}

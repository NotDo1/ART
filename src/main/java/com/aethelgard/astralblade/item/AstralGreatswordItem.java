package com.aethelgard.astralblade.item;

import com.aethelgard.astralblade.entity.SlashWaveEntity;
import com.aethelgard.astralblade.network.CameraFxPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class AstralGreatswordItem extends Item {
    private static final Map<UUID, Integer> COMBO_STAGE = new HashMap<>();
    private static final Map<UUID, Long> COMBO_LAST_HIT = new HashMap<>();

    public AstralGreatswordItem(Properties properties) {
        super(properties);
    }

    // LEFT-CLICK: 3-Hit Astral Combo with sweeping crescent particles, crit sparks & camera punch
    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (attacker.level() instanceof ServerLevel level) {
            long now = level.getGameTime();
            UUID id = attacker.getUUID();
            long last = COMBO_LAST_HIT.getOrDefault(id, -100L);
            int stage = (now - last <= 32L) ? ((COMBO_STAGE.getOrDefault(id, 0) + 1) % 3) : 0;
            COMBO_STAGE.put(id, stage);
            COMBO_LAST_HIT.put(id, now);

            Vec3 center = target.position().add(0.0, target.getBbHeight() * 0.55, 0.0);
            Vec3 right = attacker.getLookAngle().cross(new Vec3(0, 1, 0)).normalize();
            Vec3 up = new Vec3(0, 1, 0);

            // Draw dramatic tilted crescent slash arc
            float tilt = (stage == 0) ? 0.25F : (stage == 1 ? -0.45F : 0.0F);
            int count = (stage == 2) ? 26 : 16;
            double radius = (stage == 2) ? 2.6 : 1.9;

            for (int i = 0; i < count; i++) {
                double t = -1.2 + (2.4 * i / (count - 1));
                Vec3 offset = right.scale(Math.sin(t) * radius)
                        .add(up.scale(Math.sin(t * 0.9) * tilt * radius + (stage == 2 ? Math.cos(t) * 0.35 : 0.0)))
                        .add(attacker.getLookAngle().scale(Math.cos(t) * 0.75));
                Vec3 p = center.add(offset);

                level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0.01);
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.x, p.y, p.z, 1, 0.03, 0.03, 0.03, 0.02);
                if (i % 3 == 0) {
                    level.sendParticles(ParticleTypes.ENCHANTED_HIT, p.x, p.y, p.z, 2, 0.05, 0.05, 0.05, 0.08);
                }
            }
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, center.x, center.y, center.z, 1, 0, 0, 0, 0);

            // Bonus damage & finisher flourish on 3rd hit
            float bonusDmg = (stage == 2) ? 11.0F : 5.5F;
            target.hurtServer(level, level.damageSources().magic(), bonusDmg);

            if (stage == 2) {
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, center.x, center.y, center.z, 24, 0.5, 0.5, 0.5, 0.25);
                level.playSound(null, center.x, center.y, center.z,
                        SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.65F, 1.85F);
                target.push(attacker.getLookAngle().x * 0.65, 0.42, attacker.getLookAngle().z * 0.65);
            } else {
                level.playSound(null, center.x, center.y, center.z,
                        SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 1.15F + stage * 0.2F);
            }

            if (attacker instanceof ServerPlayer sp) {
                ServerPlayNetworking.send(sp, new CameraFxPayload(stage == 2 ? 0.42F : 0.16F, stage == 2 ? 9 : 4, stage == 2 ? 4.0F : 1.5F));
            }
        }
        super.hurtEnemy(stack, target, attacker);
    }

    // RIGHT-CLICK: Trảm Khí (Astral Crescent Wave)
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide() && level instanceof ServerLevel serverLevel) {
            Vec3 look = player.getLookAngle().normalize();
            Vec3 spawn = player.getEyePosition().add(look.scale(1.4)).subtract(0.0, 0.2, 0.0);

            SlashWaveEntity wave = new SlashWaveEntity(serverLevel, player, spawn, look);
            serverLevel.addFreshEntity(wave);

            // Casting burst ring around blade
            Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
            for (int i = 0; i < 18; i++) {
                double a = (i / 18.0) * Math.PI * 2.0;
                Vec3 p = spawn.add(right.scale(Math.cos(a) * 0.95)).add(0, Math.sin(a) * 0.45, 0);
                serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0.03);
            }

            serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.15F, 0.72F);
            serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9F, 1.45F);

            player.getCooldowns().addCooldown(stack, 18);
            player.swing(hand, true);

            if (player instanceof ServerPlayer sp) {
                ServerPlayNetworking.send(sp, new CameraFxPayload(0.22F, 6, 3.2F));
            }
        }
        return InteractionResult.SUCCESS;
    }
}

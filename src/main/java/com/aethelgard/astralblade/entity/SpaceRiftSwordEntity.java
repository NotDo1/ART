package com.aethelgard.astralblade.entity;

import com.aethelgard.astralblade.AstralBladeMod;
import com.aethelgard.astralblade.network.CameraFxPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/**
 * Multi-phase cinematic sequence:
 *  Phase 1 (0..22 ticks): Space Rift tears open overhead with swirling void vortex.
 *  Phase 2 (22..36 ticks): Colossal spectral blade plunges down from the rift.
 *  Phase 3 (tick 36): Cataclysmic ground impact, shockwave ring, AoE damage & screen shake.
 *  Phase 4 (36..96 ticks): Giant sword stays planted in the ground pulsing runes, then dissolves.
 */
public class SpaceRiftSwordEntity extends Entity {
    private static final int RIFT_END = 22;
    private static final int IMPACT_TICK = 36;
    private static final int TOTAL_LIFE = 96;

    private UUID ownerId;
    private Vec3 groundTarget = Vec3.ZERO;
    private int ageTicks = 0;

    public SpaceRiftSwordEntity(EntityType<? extends SpaceRiftSwordEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public SpaceRiftSwordEntity(ServerLevel level, Vec3 target, LivingEntity owner) {
        this(AstralBladeMod.SPACE_RIFT_ENTITY, level);
        this.groundTarget = target;
        this.ownerId = owner.getUUID();
        this.setPos(target);
        level.playSound(null, target.x, target.y + 8.0, target.z,
                SoundEvents.END_PORTAL_SPAWN, SoundSource.PLAYERS, 1.35F, 0.68F);
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {}

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.ageTicks = input.getIntOr("Age", 0);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("Age", this.ageTicks);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;

        ageTicks++;
        if (ageTicks > TOTAL_LIFE) {
            // Final stardust shatter
            for (int i = 0; i < 42; i++) {
                double y = groundTarget.y + (i / 42.0) * 8.5;
                level.sendParticles(ParticleTypes.END_ROD, groundTarget.x, y, groundTarget.z, 1, 0.45, 0.25, 0.45, 0.08);
            }
            discard();
            return;
        }

        Vec3 riftCenter = groundTarget.add(0.0, 12.5, 0.0);

        // PHASE 1: Space Rift Portal Opening
        if (ageTicks <= RIFT_END) {
            double progress = ageTicks / (double) RIFT_END;
            double radius = 1.0 + progress * 4.2;

            for (int i = 0; i < 22; i++) {
                double a = (i / 22.0) * Math.PI * 2.0 + ageTicks * 0.22;
                double rx = Math.cos(a) * radius;
                double rz = Math.sin(a) * radius;
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, riftCenter.x + rx, riftCenter.y, riftCenter.z + rz, 1, 0, -0.05, 0, 0.08);
                if (i % 2 == 0) {
                    level.sendParticles(ParticleTypes.END_ROD, riftCenter.x + rx * 0.72, riftCenter.y, riftCenter.z + rz * 0.72, 1, 0.02, 0.02, 0.02, 0.01);
                }
            }

            // Ground warning magic circle
            for (int i = 0; i < 16; i++) {
                double a = (i / 16.0) * Math.PI * 2.0 - ageTicks * 0.14;
                double gr = 2.0 + progress * 5.8;
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                        groundTarget.x + Math.cos(a) * gr, groundTarget.y + 0.15, groundTarget.z + Math.sin(a) * gr,
                        1, 0.02, 0.05, 0.02, 0.01);
            }
        }
        // PHASE 2: Colossal Blade Descending
        else if (ageTicks < IMPACT_TICK) {
            double p = (ageTicks - RIFT_END) / (double) (IMPACT_TICK - RIFT_END);
            double eased = p * p;
            double tipY = riftCenter.y - eased * 12.5;
            spawnGiantSwordParticles(level, new Vec3(groundTarget.x, tipY, groundTarget.z), 1.0);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, groundTarget.x, tipY + 2.0, groundTarget.z, 12, 0.4, 0.8, 0.4, 0.18);
        }
        // PHASE 3: Cataclysmic Impact
        else if (ageTicks == IMPACT_TICK) {
            triggerImpact(level);
        }
        // PHASE 4: Planted Sword Pulsing in Ground
        else {
            spawnGiantSwordParticles(level, groundTarget, 0.75);
            if (ageTicks % 6 == 0) {
                for (int i = 0; i < 14; i++) {
                    double a = (i / 14.0) * Math.PI * 2.0;
                    level.sendParticles(ParticleTypes.ENCHANT,
                            groundTarget.x + Math.cos(a) * 3.8, groundTarget.y + 0.25, groundTarget.z + Math.sin(a) * 3.8,
                            1, 0.05, 0.35, 0.05, 0.15);
                }
            }
        }
    }

    private void spawnGiantSwordParticles(ServerLevel level, Vec3 tipPos, double density) {
        int steps = (int) (18 * density);
        for (int i = 0; i <= steps; i++) {
            double y = i * 0.48;
            double width = (i < 3) ? (i * 0.18) : 0.45;
            level.sendParticles(ParticleTypes.END_ROD, tipPos.x, tipPos.y + y, tipPos.z, 1, width * 0.25, 0.05, width * 0.25, 0.005);
            if (i >= 4 && i <= steps - 4) {
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, tipPos.x + width, tipPos.y + y, tipPos.z, 1, 0.02, 0.02, 0.02, 0.005);
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, tipPos.x - width, tipPos.y + y, tipPos.z, 1, 0.02, 0.02, 0.02, 0.005);
            }
        }
        // Ornate giant crossguard at y = 6.2
        for (int j = -4; j <= 4; j++) {
            level.sendParticles(ParticleTypes.WAX_OFF, tipPos.x + j * 0.48, tipPos.y + 6.2, tipPos.z, 1, 0.03, 0.03, 0.03, 0.01);
        }
    }

    private void triggerImpact(ServerLevel level) {
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, groundTarget.x, groundTarget.y + 0.5, groundTarget.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.SONIC_BOOM, groundTarget.x, groundTarget.y + 1.1, groundTarget.z, 1, 0, 0, 0, 0);

        // Expanding arcane shockwave rings
        for (int r = 1; r <= 3; r++) {
            double rad = r * 2.6;
            int count = 24 + r * 8;
            for (int i = 0; i < count; i++) {
                double a = (i / (double) count) * Math.PI * 2.0;
                double px = groundTarget.x + Math.cos(a) * rad;
                double pz = groundTarget.z + Math.sin(a) * rad;
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, px, groundTarget.y + 0.25, pz, 1, 0.05, 0.15, 0.05, 0.12);
                level.sendParticles(ParticleTypes.END_ROD, px, groundTarget.y + 0.45, pz, 1, 0.08, 0.35, 0.08, 0.18);
            }
        }

        // Massive layered impact audio
        level.playSound(null, groundTarget.x, groundTarget.y, groundTarget.z,
                SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1.4F, 0.52F);
        level.playSound(null, groundTarget.x, groundTarget.y, groundTarget.z,
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.5F, 0.65F);
        level.playSound(null, groundTarget.x, groundTarget.y, groundTarget.z,
                SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 1.8F, 0.75F);

        // AoE Damage & knockup (radius 8.5)
        AABB aoe = new AABB(groundTarget, groundTarget).inflate(8.5, 4.5, 8.5);
        List<LivingEntity> victims = level.getEntitiesOfClass(LivingEntity.class, aoe,
                e -> e.isAlive() && !e.getUUID().equals(ownerId));
        for (LivingEntity e : victims) {
            e.hurtServer(level, level.damageSources().magic(), 26.0F);
            Vec3 away = e.position().subtract(groundTarget).normalize();
            e.push(away.x * 0.95, 0.72, away.z * 0.95);
            e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 1));
            e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120, 0));
        }

        // Send heavy camera shake & FOV punch to all nearby players
        for (ServerPlayer sp : level.getEntitiesOfClass(ServerPlayer.class, aoe.inflate(14.0))) {
            ServerPlayNetworking.send(sp, new CameraFxPayload(1.15F, 18, 10.5F));
        }
    }
}

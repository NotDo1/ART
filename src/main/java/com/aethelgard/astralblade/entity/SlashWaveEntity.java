package com.aethelgard.astralblade.entity;

import com.aethelgard.astralblade.AstralBladeMod;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class SlashWaveEntity extends Entity {
    private static final int MAX_LIFE = 42;
    private UUID ownerId;
    private Vec3 direction = new Vec3(0, 0, 1);
    private int ageTicks = 0;
    private final Set<UUID> hitEntities = new HashSet<>();

    public SlashWaveEntity(EntityType<? extends SlashWaveEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public SlashWaveEntity(ServerLevel level, LivingEntity owner, Vec3 pos, Vec3 dir) {
        this(AstralBladeMod.SLASH_WAVE_ENTITY, level);
        this.ownerId = owner.getUUID();
        this.direction = dir.normalize();
        this.setPos(pos);
        this.setDeltaMovement(this.direction.scale(1.38));
        this.setYRot((float) (Math.atan2(this.direction.x, this.direction.z) * 180.0 / Math.PI));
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
        ageTicks++;
        if (ageTicks > MAX_LIFE) {
            discard();
            return;
        }

        Vec3 vel = direction.scale(1.38);
        setDeltaMovement(vel);
        move(MoverType.SELF, vel);

        if (level() instanceof ServerLevel level) {
            Vec3 pos = position();
            Vec3 right = direction.cross(new Vec3(0, 1, 0)).normalize();
            if (right.lengthSqr() < 1e-4) right = new Vec3(1, 0, 0);

            // Render gorgeous sweeping crescent ribbon trail
            for (int i = -6; i <= 6; i++) {
                double frac = i / 6.0;
                double curve = (1.0 - frac * frac) * 0.95;
                Vec3 p = pos.add(right.scale(frac * 2.15)).add(direction.scale(curve));
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0.01);
                if (i % 2 == 0) {
                    level.sendParticles(ParticleTypes.END_ROD, p.x, p.y + 0.12, p.z, 1, 0.02, 0.02, 0.02, 0.005);
                }
                if (Math.abs(i) == 6) {
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 1, 0.04, 0.04, 0.04, 0.08);
                }
            }

            // Slice through enemies in wide crescent box
            AABB box = getBoundingBox().inflate(1.6, 0.9, 1.6);
            List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e.isAlive() && !e.getUUID().equals(ownerId) && !hitEntities.contains(e.getUUID()));

            for (LivingEntity target : targets) {
                hitEntities.add(target.getUUID());
                target.hurtServer(level, level.damageSources().magic(), 14.0F);
                target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0));
                target.push(direction.x * 0.75, 0.25, direction.z * 0.75);

                level.sendParticles(ParticleTypes.ENCHANTED_HIT, target.getX(), target.getY() + 1.0, target.getZ(), 14, 0.35, 0.45, 0.35, 0.15);
                level.playSound(null, target.getX(), target.getY(), target.getZ(),
                        SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0F, 1.25F);
            }

            // Block impact bloom
            if (level.getBlockState(blockPosition()).isSolidRender()) {
                level.sendParticles(ParticleTypes.EXPLOSION, pos.x, pos.y, pos.z, 1, 0, 0, 0, 0);
                level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 22, 0.6, 0.4, 0.6, 0.18);
                level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.1F, 0.8F);
                discard();
            }
        }
    }
}

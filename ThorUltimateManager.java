package com.thorhammer;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class ThorUltimateManager {
    private static final long COOLDOWN_TICKS = 600L; // 30 seconds
    private static final int LAUNCH_MAX_TICKS = 12;
    private static final int HOVER_TICKS = 30;       // 1.5 seconds to aim
    private static final int DASH_MAX_TICKS = 14;
    private static final int FALL_IMMUNE_TICKS = 45;
    private static final double DASH_SPEED = 1.75;   // Elytra + Firework speed
    private static final float DASH_DAMAGE = 15.0F;

    private enum Phase {
        LAUNCH,
        HOVER,
        DASH,
        FALL_SAFE
    }

    private static class UltimateState {
        Phase phase;
        int ticksInPhase;
        Vec3d dashDir = Vec3d.ZERO;
        final Set<UUID> hitEntities = new HashSet<>();

        UltimateState(Phase phase) {
            this.phase = phase;
            this.ticksInPhase = 0;
        }
    }

    private static final Map<UUID, UltimateState> ACTIVE = new HashMap<>();
    private static final Map<UUID, Long> COOLDOWNS = new HashMap<>();

    public static void activate(ServerPlayerEntity player) {
        if (!player.isAlive() || player.isSpectator()) {
            return;
        }
        if (!player.getMainHandStack().isOf(Items.MACE)) {
            return;
        }

        UUID uuid = player.getUuid();
        if (ACTIVE.containsKey(uuid) && ACTIVE.get(uuid).phase != Phase.FALL_SAFE) {
            return;
        }

        long now = player.getEntityWorld().getServer().getTicks();
        long readyAt = COOLDOWNS.getOrDefault(uuid, 0L);
        if (now < readyAt) {
            long secLeft = (readyAt - now + 19) / 20;
            player.sendMessage(Text.literal("Ульта перезаряжается: " + secLeft + " сек."), true);
            return;
        }

        COOLDOWNS.put(uuid, now + COOLDOWN_TICKS);

        UltimateState state = new UltimateState(Phase.LAUNCH);
        ACTIVE.put(uuid, state);

        player.setVelocity(player.getVelocity().x * 0.25, 1.15, player.getVelocity().z * 0.25);
        player.velocityDirty = true;
        player.fallDistance = 0.0F;

        ServerWorld world = (ServerWorld) player.getEntityWorld();
        world.playSound(
            null,
            player.getX(),
            player.getY(),
            player.getZ(),
            SoundEvents.ENTITY_BREEZE_JUMP,
            SoundCategory.PLAYERS,
            1.2F,
            0.9F
        );
    }

    public static void onDisconnect(ServerPlayerEntity player) {
        ACTIVE.remove(player.getUuid());
        player.setNoGravity(false);
    }

    public static void tick(MinecraftServer server) {
        if (ACTIVE.isEmpty()) {
            return;
        }

        Iterator<Map.Entry<UUID, UltimateState>> it = ACTIVE.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, UltimateState> entry = it.next();
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
            UltimateState state = entry.getValue();

            if (player == null || !player.isAlive() || player.isSpectator()) {
                if (player != null) {
                    player.setNoGravity(false);
                }
                it.remove();
                continue;
            }

            ServerWorld world = (ServerWorld) player.getEntityWorld();
            state.ticksInPhase++;

            switch (state.phase) {
                case LAUNCH -> {
                    player.fallDistance = 0.0F;
                    spawnVortexParticles(world, player, 14, 1.1);

                    if (state.ticksInPhase >= LAUNCH_MAX_TICKS || (state.ticksInPhase >= 6 && player.getVelocity().y <= 0.08)) {
                        // Strike lightning directly at the player in mid-air (not on the ground)
                        LightningEntity selfBolt = EntityType.LIGHTNING_BOLT.create(world, SpawnReason.TRIGGERED);
                        if (selfBolt != null) {
                            selfBolt.refreshPositionAfterTeleport(player.getX(), player.getY(), player.getZ());
                            selfBolt.setCosmetic(true);
                            world.spawnEntity(selfBolt);
                        }

                        // Grant Regeneration effect after being struck
                        player.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 100, 1));

                        player.setNoGravity(true);
                        player.setVelocity(0.0, 0.0, 0.0);
                        player.velocityDirty = true;

                        state.phase = Phase.HOVER;
                        state.ticksInPhase = 0;
                    }
                }
                case HOVER -> {
                    player.setNoGravity(true);
                    player.setVelocity(0.0, 0.0, 0.0);
                    player.velocityDirty = true;
                    player.fallDistance = 0.0F;

                    spawnVortexParticles(world, player, 18, 1.3);

                    if (state.ticksInPhase >= HOVER_TICKS) {
                        player.setNoGravity(false);
                        state.dashDir = player.getRotationVec(1.0F).normalize();
                        player.setVelocity(state.dashDir.multiply(DASH_SPEED));
                        player.velocityDirty = true;
                        player.useRiptide(DASH_MAX_TICKS, 0.0F, player.getMainHandStack());

                        world.playSound(
                            null,
                            player.getX(),
                            player.getY(),
                            player.getZ(),
                            SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH,
                            SoundCategory.PLAYERS,
                            1.3F,
                            1.1F
                        );

                        state.phase = Phase.DASH;
                        state.ticksInPhase = 0;
                    }
                }
                case DASH -> {
                    player.fallDistance = 0.0F;
                    player.setVelocity(state.dashDir.multiply(DASH_SPEED));
                    player.velocityDirty = true;

                    world.spawnParticles(
                        ParticleTypes.ELECTRIC_SPARK,
                        player.getX(),
                        player.getY() + 1.0,
                        player.getZ(),
                        10,
                        0.4,
                        0.4,
                        0.4,
                        0.05
                    );

                    Box hitBox = player.getBoundingBox().expand(1.6);
                    List<LivingEntity> targets = world.getEntitiesByClass(
                        LivingEntity.class,
                        hitBox,
                        entity -> entity != player && entity.isAlive() && !entity.isSpectator() && !state.hitEntities.contains(entity.getUuid())
                    );

                    if (!targets.isEmpty()) {
                        for (LivingEntity target : targets) {
                            state.hitEntities.add(target.getUuid());
                            boolean wasOnFire = target.isOnFire();

                            target.damage(world, player.getDamageSources().playerAttack(player), DASH_DAMAGE);

                            LightningEntity bolt = EntityType.LIGHTNING_BOLT.create(world, SpawnReason.TRIGGERED);
                            if (bolt != null) {
                                bolt.refreshPositionAfterTeleport(target.getX(), target.getY(), target.getZ());
                                bolt.setCosmetic(true);
                                world.spawnEntity(bolt);

                                if (target.isAlive()) {
                                    target.timeUntilRegen = 0;
                                    target.onStruckByLightning(world, bolt);
                                    if (!wasOnFire) {
                                        target.setFireTicks(0);
                                    }
                                }
                            }
                        }

                        player.setVelocity(state.dashDir.multiply(0.25));
                        player.velocityDirty = true;
                        state.phase = Phase.FALL_SAFE;
                        state.ticksInPhase = 0;
                    } else if (state.ticksInPhase >= DASH_MAX_TICKS) {
                        state.phase = Phase.FALL_SAFE;
                        state.ticksInPhase = 0;
                    }
                }
                case FALL_SAFE -> {
                    player.fallDistance = 0.0F;
                    if (player.isOnGround() || state.ticksInPhase >= FALL_IMMUNE_TICKS) {
                        it.remove();
                    }
                }
            }
        }
    }

    private static void spawnVortexParticles(ServerWorld world, ServerPlayerEntity player, int count, double radius) {
        double time = player.age * 0.45;
        for (int i = 0; i < count; i++) {
            double angle = time + (Math.PI * 2.0 * i) / count;
            double yOff = (i / (double) count) * 2.0;
            double px = player.getX() + Math.cos(angle) * radius;
            double pz = player.getZ() + Math.sin(angle) * radius;
            world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, px, player.getY() + yOff, pz, 1, 0.0, 0.0, 0.0, 0.0);
        }
        world.spawnParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.5, player.getZ(), 2, 0.4, 0.3, 0.4, 0.02);
    }
}

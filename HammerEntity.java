package com.thorhammer.entity;

import com.thorhammer.ThorHammerMod;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.List;

public class HammerEntity extends PersistentProjectileEntity {
    private static final double MAX_DISTANCE = 15.0;
    private static final double LIGHTNING_RADIUS = 10.0;
    private static final float AOE_DAMAGE = 3.0F;
    private static final int STUCK_TICKS_BEFORE_RETURN = 20;
    private static final double KNOCKBACK_HORIZONTAL = 0.75;
    private static final double KNOCKBACK_VERTICAL = 0.36;

    private static final TrackedData<Boolean> RETURNING = DataTracker.registerData(
        HammerEntity.class,
        TrackedDataHandlerRegistry.BOOLEAN
    );

    private boolean dealtDamage = false;
    private Vec3d throwOrigin = null;
    private int stuckTicks = 0;

    public HammerEntity(EntityType<? extends HammerEntity> type, World world) {
        super(type, world);
        this.setNoGravity(true);
    }

    public HammerEntity(World world, LivingEntity owner, ItemStack stack) {
        super(ThorHammerMod.HAMMER_ENTITY, owner, world, stack, null);
        this.setNoGravity(true);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(RETURNING, false);
    }

    public void setThrowOrigin(Vec3d origin) {
        this.throwOrigin = origin;
    }

    public boolean isReturning() {
        return this.dataTracker.get(RETURNING);
    }

    private void setReturning(boolean returning) {
        this.dataTracker.set(RETURNING, returning);
    }

    @Override
    protected ItemStack getDefaultItemStack() {
        return new ItemStack(Items.MACE);
    }

    @Override
    protected double getGravity() {
        return 0.0;
    }

    @Override
    protected SoundEvent getHitSound() {
        return SoundEvents.ITEM_TRIDENT_HIT_GROUND;
    }

    @Override
    protected boolean canHit(Entity entity) {
        if (this.isReturning()) {
            return false;
        }
        return super.canHit(entity);
    }

    @Override
    public void tick() {
        if (!this.getEntityWorld().isClient()) {
            if (this.isReturning()) {
                Entity owner = this.getOwner();
                if (owner == null || !owner.isAlive() || (owner instanceof ServerPlayerEntity sp && sp.isSpectator())) {
                    if (this.pickupType == PickupPermission.ALLOWED && this.getEntityWorld() instanceof ServerWorld serverWorld) {
                        this.dropStack(serverWorld, this.asItemStack(), 0.1F);
                    }
                    this.discard();
                    return;
                }

                this.setNoClip(true);
                Vec3d toOwner = owner.getEyePos().subtract(this.getEntityPos());
                double dist = toOwner.length();
                if (dist < 1.5 && owner instanceof PlayerEntity player) {
                    if (this.tryPickup(player)) {
                        player.sendPickup(this, 1);
                        this.discard();
                        return;
                    }
                }

                Vec3d dir = dist > 1.0E-4 ? toOwner.normalize() : Vec3d.ZERO;
                this.setVelocity(this.getVelocity().multiply(0.85).add(dir.multiply(0.30)));
            } else if (this.isInGround()) {
                this.stuckTicks++;
                if (this.stuckTicks >= STUCK_TICKS_BEFORE_RETURN) {
                    this.startReturning();
                }
            } else {
                if (this.throwOrigin == null || this.getEntityPos().squaredDistanceTo(this.throwOrigin) >= MAX_DISTANCE * MAX_DISTANCE) {
                    this.startReturning();
                }
            }
        }

        super.tick();
    }

    private void startReturning() {
        this.setReturning(true);
        this.setInGround(false);
        this.setNoClip(true);
        this.playSound(SoundEvents.ITEM_TRIDENT_RETURN, 2.0F, 1.0F);
    }

    @Override
    protected void onBlockHit(BlockHitResult blockHitResult) {
        super.onBlockHit(blockHitResult);
        this.stuckTicks = 0;
    }

    @Override
    protected void onEntityHit(EntityHitResult entityHitResult) {
        if (this.dealtDamage || this.isReturning()) {
            return;
        }

        Entity hitEntity = entityHitResult.getEntity();
        Entity owner = this.getOwner();
        if (hitEntity == owner) {
            return;
        }

        this.dealtDamage = true;

        if (this.getEntityWorld() instanceof ServerWorld serverWorld) {
            Box area = hitEntity.getBoundingBox().expand(LIGHTNING_RADIUS);
            List<LivingEntity> targets = serverWorld.getEntitiesByClass(
                LivingEntity.class,
                area,
                entity -> entity.isAlive()
                    && !entity.isSpectator()
                    && entity != owner
                    && entity.squaredDistanceTo(hitEntity) <= LIGHTNING_RADIUS * LIGHTNING_RADIUS
            );

            DamageSource source = this.getDamageSources().thrown(this, owner != null ? owner : this);
            for (LivingEntity target : targets) {
                boolean wasOnFire = target.isOnFire();
                target.damage(serverWorld, source, AOE_DAMAGE);

                LightningEntity lightning = EntityType.LIGHTNING_BOLT.create(serverWorld, SpawnReason.TRIGGERED);
                if (lightning != null) {
                    lightning.refreshPositionAfterTeleport(target.getX(), target.getY(), target.getZ());
                    lightning.setCosmetic(true);
                    serverWorld.spawnEntity(lightning);

                    if (target.isAlive()) {
                        target.timeUntilRegen = 0;
                        target.onStruckByLightning(serverWorld, lightning);
                        if (!wasOnFire) {
                            target.setFireTicks(0);
                        }
                    }
                }

                if (target.isAlive()) {
                    double dx = target.getX() - hitEntity.getX();
                    double dz = target.getZ() - hitEntity.getZ();
                    double horizSq = dx * dx + dz * dz;
                    if (horizSq < 1.0E-4) {
                        Vec3d hammerVel = this.getVelocity();
                        double hLen = Math.hypot(hammerVel.x, hammerVel.z);
                        if (hLen > 1.0E-4) {
                            dx = hammerVel.x / hLen;
                            dz = hammerVel.z / hLen;
                        } else {
                            double angle = serverWorld.getRandom().nextDouble() * Math.PI * 2.0;
                            dx = Math.cos(angle);
                            dz = Math.sin(angle);
                        }
                    } else {
                        double horizLen = Math.sqrt(horizSq);
                        dx /= horizLen;
                        dz /= horizLen;
                    }

                    target.setVelocity(dx * KNOCKBACK_HORIZONTAL, KNOCKBACK_VERTICAL, dz * KNOCKBACK_HORIZONTAL);
                    target.velocityDirty = true;
                }
            }

            this.playSound(SoundEvents.ITEM_TRIDENT_HIT, 1.0F, 1.0F);
            this.setVelocity(this.getVelocity().multiply(-0.2));
            this.startReturning();
        }
    }

    @Override
    protected boolean tryPickup(PlayerEntity player) {
        if (!this.isOwner(player)) {
            return false;
        }
        if (this.pickupType == PickupPermission.CREATIVE_ONLY) {
            return player.isInCreativeMode();
        }
        return player.getInventory().insertStack(this.asItemStack());
    }

    @Override
    public boolean shouldRender(double cameraX, double cameraY, double cameraZ) {
        return true;
    }
}

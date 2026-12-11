package com.thorhammer;

import com.thorhammer.entity.HammerEntity;
import com.thorhammer.network.ThorUltimatePayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

public class ThorHammerMod implements ModInitializer {
    public static final String MOD_ID = "thorhammer";
    private static final double THROW_SPEED = 2.0;

    public static final RegistryKey<EntityType<?>> HAMMER_ENTITY_KEY = RegistryKey.of(
        RegistryKeys.ENTITY_TYPE,
        Identifier.of(MOD_ID, "thor_hammer")
    );

    public static final EntityType<HammerEntity> HAMMER_ENTITY = Registry.register(
        Registries.ENTITY_TYPE,
        HAMMER_ENTITY_KEY,
        EntityType.Builder.<HammerEntity>create(HammerEntity::new, SpawnGroup.MISC)
            .dimensions(0.5F, 0.5F)
            .maxTrackingRange(8)
            .trackingTickInterval(10)
            .build(HAMMER_ENTITY_KEY)
    );

    @Override
    public void onInitialize() {
        UseItemCallback.EVENT.register((player, world, hand) -> {
            if (player.isSpectator()) {
                return ActionResult.PASS;
            }

            ItemStack stack = player.getStackInHand(hand);
            if (!stack.isOf(Items.MACE)) {
                return ActionResult.PASS;
            }

            if (player.getItemCooldownManager().isCoolingDown(stack)) {
                return ActionResult.FAIL;
            }

            if (!world.isClient()) {
                ItemStack thrownStack = stack.copyWithCount(1);
                HammerEntity hammer = new HammerEntity(world, player, thrownStack);

                Vec3d eyePos = player.getEyePos();
                Vec3d look = player.getRotationVec(1.0F).normalize();

                hammer.setPosition(
                    eyePos.x + look.x * 0.5,
                    eyePos.y + look.y * 0.5 - 0.1,
                    eyePos.z + look.z * 0.5
                );
                hammer.setThrowOrigin(hammer.getEntityPos());
                hammer.setVelocity(look.x * THROW_SPEED, look.y * THROW_SPEED, look.z * THROW_SPEED);
                hammer.updateRotation();

                hammer.pickupType = player.isInCreativeMode()
                    ? PersistentProjectileEntity.PickupPermission.CREATIVE_ONLY
                    : PersistentProjectileEntity.PickupPermission.ALLOWED;

                world.spawnEntity(hammer);

                world.playSound(
                    null,
                    player.getX(),
                    player.getY(),
                    player.getZ(),
                    SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,
                    SoundCategory.PLAYERS,
                    1.0F,
                    0.85F
                );

                player.getItemCooldownManager().set(thrownStack, 10);

                if (!player.isInCreativeMode()) {
                    stack.decrement(1);
                }
            }

            return ActionResult.SUCCESS;
        });

        PayloadTypeRegistry.playC2S().register(ThorUltimatePayload.ID, ThorUltimatePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ThorUltimatePayload.ID, (payload, context) ->
            context.server().execute(() -> ThorUltimateManager.activate(context.player()))
        );

        ServerTickEvents.END_SERVER_TICK.register(ThorUltimateManager::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
            ThorUltimateManager.onDisconnect(handler.player)
        );
    }
}

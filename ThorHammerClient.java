package com.thorhammer;

import com.thorhammer.client.HammerEntityModel;
import com.thorhammer.client.HammerEntityRenderer;
import com.thorhammer.network.ThorUltimatePayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

@Environment(EnvType.CLIENT)
public class ThorHammerClient implements ClientModInitializer {
    private static final KeyBinding.Category THOR_CATEGORY =
        KeyBinding.Category.create(Identifier.of(ThorHammerMod.MOD_ID, "main"));

    private static KeyBinding ultimateKey;

    @Override
    public void onInitializeClient() {
        EntityModelLayerRegistry.registerModelLayer(HammerEntityModel.LAYER, HammerEntityModel::getTexturedModelData);
        EntityRendererRegistry.register(ThorHammerMod.HAMMER_ENTITY, HammerEntityRenderer::new);

        ultimateKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.thorhammer.ultimate",
            InputUtil.Type.KEYSYM,
            GLFW.GLFW_KEY_X,
            THOR_CATEGORY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (ultimateKey.wasPressed()) {
                if (client.player != null && client.player.getMainHandStack().isOf(Items.MACE)) {
                    ClientPlayNetworking.send(new ThorUltimatePayload());
                }
            }
        });
    }
}

package com.thorhammer.client;

import com.thorhammer.ThorHammerMod;
import com.thorhammer.entity.HammerEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

@Environment(EnvType.CLIENT)
public class HammerEntityRenderer extends EntityRenderer<HammerEntity, HammerEntityRenderState> {
    private static final Identifier TEXTURE = Identifier.of(ThorHammerMod.MOD_ID, "textures/entity/thor_hammer.png");
    private final HammerEntityModel model;

    public HammerEntityRenderer(EntityRendererFactory.Context context) {
        super(context);
        this.model = new HammerEntityModel(context.getPart(HammerEntityModel.LAYER));
    }

    @Override
    public HammerEntityRenderState createRenderState() {
        return new HammerEntityRenderState();
    }

    @Override
    public void updateRenderState(HammerEntity entity, HammerEntityRenderState state, float tickProgress) {
        super.updateRenderState(entity, state, tickProgress);
        state.yaw = entity.getLerpedYaw(tickProgress);
        state.pitch = entity.getLerpedPitch(tickProgress);
        state.shake = Math.max(0.0F, entity.shake - tickProgress);
    }

    @Override
    public void render(
        HammerEntityRenderState state,
        MatrixStack matrices,
        OrderedRenderCommandQueue queue,
        CameraRenderState cameraState
    ) {
        matrices.push();
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(state.yaw - 90.0F));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(state.pitch + 90.0F));
        queue.submitModel(
            this.model,
            state,
            matrices,
            RenderLayers.entitySolid(TEXTURE),
            state.light,
            OverlayTexture.DEFAULT_UV,
            state.outlineColor,
            null
        );
        matrices.pop();
        super.render(state, matrices, queue, cameraState);
    }
}

package com.thorhammer.client;

import com.thorhammer.ThorHammerMod;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.util.Identifier;

@Environment(EnvType.CLIENT)
public class HammerEntityModel extends EntityModel<HammerEntityRenderState> {
    public static final EntityModelLayer LAYER = new EntityModelLayer(
        Identifier.of(ThorHammerMod.MOD_ID, "thor_hammer"),
        "main"
    );

    public HammerEntityModel(ModelPart root) {
        super(root);
    }

    public static TexturedModelData getTexturedModelData() {
        ModelData modelData = new ModelData();
        ModelPartData root = modelData.getRoot();

        root.addChild(
            "head",
            ModelPartBuilder.create().uv(0, 0).cuboid(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F),
            ModelTransform.origin(0.0F, 0.0F, 0.0F)
        );
        root.addChild(
            "top_nub",
            ModelPartBuilder.create().uv(32, 0).cuboid(-1.0F, -10.0F, -1.0F, 2.0F, 2.0F, 2.0F),
            ModelTransform.origin(0.0F, 0.0F, 0.0F)
        );
        root.addChild(
            "handle",
            ModelPartBuilder.create().uv(0, 16).cuboid(-1.0F, 0.0F, -1.0F, 2.0F, 10.0F, 2.0F),
            ModelTransform.origin(0.0F, 0.0F, 0.0F)
        );
        root.addChild(
            "pommel",
            ModelPartBuilder.create().uv(12, 16).cuboid(-1.5F, 10.0F, -1.5F, 3.0F, 3.0F, 3.0F),
            ModelTransform.origin(0.0F, 0.0F, 0.0F)
        );

        return TexturedModelData.of(modelData, 64, 32);
    }
}

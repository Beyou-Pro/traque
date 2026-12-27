package dev.wyverncraft.client.dummy;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.rules.SparringMove;
import dev.wyverncraft.beast.rules.SparringProgram;
import dev.wyverncraft.dummy.SparringDummy;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** The cloth around the belly of a sparring dummy: its colour and its marks tell the program, awake or asleep. */
final class SparringBand extends RenderLayer<SparringDummy, SparringDummyModel> {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(Wyverncraft.id("sparring_dummy"), "band");
    private static final RenderType CLOTH = RenderType.entityCutoutNoCull(Wyverncraft.id("textures/entity/sparring_dummy_bands.png"));
    /** Never darker than this, so that it can still be read at night. */
    private static final int LEAST_LIGHT = 9;

    private final ModelPart[] bands = new ModelPart[SparringProgram.values().length];

    SparringBand(RenderLayerParent<SparringDummy, SparringDummyModel> parent, ModelPart root) {
        super(parent);
        for (SparringProgram program : SparringProgram.values()) {
            bands[program.ordinal()] = root.getChild(program.name());
        }
    }

    /** One band under the other in the texture, in the order of the programs. Matches tools/make_sparring_dummy.py. */
    static LayerDefinition createLayer() {
        var mesh = new MeshDefinition();
        for (SparringProgram program : SparringProgram.values()) {
            int v = program.ordinal() * 16;
            var band = mesh.getRoot().addOrReplaceChild(program.name(), CubeListBuilder.create()
                    .texOffs(0, v).addBox(-6.5F, -7.5F, -5.5F, 13, 5, 11, new CubeDeformation(0.35F))
                    .texOffs(48, v).addBox(2.5F, -2, -5.95F, 3, 6, 0), PartPose.ZERO);
            band.addOrReplaceChild("loose_end", CubeListBuilder.create()
                    .texOffs(48, v).addBox(0, 0, 0, 3, 6, 0), PartPose.offsetAndRotation(-0.2F, -2, -6, -0.12F, 0, 0.25F));
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, SparringDummy dummy, float limbSwing,
                       float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
        if (dummy.isInvisible()) {
            return;
        }
        int lit = LightTexture.pack(Math.max(LEAST_LIGHT, LightTexture.block(light)), LightTexture.sky(light));
        int overlay = dummy.move() == SparringMove.CRUSH ? OverlayTexture.NO_OVERLAY : LivingEntityRenderer.getOverlayCoords(dummy, 0);
        pose.pushPose();
        getParentModel().toBelly(pose);
        bands[dummy.program().ordinal()].render(pose, buffers.getBuffer(CLOTH), lit, overlay);
        pose.popPose();
    }
}

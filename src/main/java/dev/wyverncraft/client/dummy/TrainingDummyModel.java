package dev.wyverncraft.client.dummy;

import dev.wyverncraft.Wyverncraft;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

import java.util.Set;
import java.util.stream.Collectors;

/** River stones and driftwood lashed to a post. The boxes match tools/make_dummy.py, which paints them. */
public class TrainingDummyModel<T extends Entity> extends HierarchicalModel<T> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Wyverncraft.id("training_dummy"), "main");
    public static final ResourceLocation TEXTURE = Wyverncraft.id("textures/entity/training_dummy.png");

    /** Everything above the base stone sways around its top. */
    private static final float PIVOT_Y = 19;

    private final ModelPart root, post, body, arms;

    public TrainingDummyModel(ModelPart root) {
        this.root = root;
        this.post = root.getChild("post");
        this.body = root.getChild("body");
        this.arms = root.getChild("arms");
    }

    public static LayerDefinition createBodyLayer() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var base = root.addOrReplaceChild("base", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-6, -5, -5, 12, 5, 10), PartPose.offsetAndRotation(0, 24, 0, 0, 0.12F, 0));
        base.addOrReplaceChild("pebble", CubeListBuilder.create()
                .texOffs(36, 57).addBox(-2, -3, -2, 4, 3, 4), PartPose.offsetAndRotation(6.5F, 0, -3.5F, 0, 0.6F, 0));

        root.addOrReplaceChild("post", CubeListBuilder.create()
                .texOffs(52, 0).addBox(-1.5F, -26, -1.5F, 3, 26, 3), PartPose.offset(0, PIVOT_Y, 0));

        var body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0, PIVOT_Y, 0));
        body.addOrReplaceChild("low_stone", CubeListBuilder.create()
                .texOffs(0, 16).addBox(-4.5F, -5, -4, 9, 5, 8), PartPose.offsetAndRotation(0.6F, 0, 0.3F, 0, -0.3F, 0.04F));
        var belly = body.addOrReplaceChild("belly_stone", CubeListBuilder.create()
                .texOffs(0, 29).addBox(-5, -7, -4, 10, 7, 8), PartPose.offsetAndRotation(-0.4F, -4.8F, 0, 0, 0.1F, -0.05F));
        belly.addOrReplaceChild("cloth", CubeListBuilder.create()
                .texOffs(0, 48).addBox(-5, -5.2F, -4, 10, 3, 8, new CubeDeformation(0.35F))
                .texOffs(36, 50).addBox(1.2F, -2, -4.45F, 3, 6, 0), PartPose.ZERO);
        belly.addOrReplaceChild("loose_end", CubeListBuilder.create()
                .texOffs(43, 50).addBox(0, 0, 0, 3, 5, 0), PartPose.offsetAndRotation(-1.2F, -2, -4.5F, -0.12F, 0, 0.25F));
        body.addOrReplaceChild("neck_rope", CubeListBuilder.create()
                .texOffs(36, 42).addBox(-2.5F, -2, -2.5F, 5, 2, 5), PartPose.offset(0, -11.6F, 0));
        body.addOrReplaceChild("cap_stone", CubeListBuilder.create()
                .texOffs(36, 29).addBox(-3.5F, -4, -3, 7, 4, 6), PartPose.offsetAndRotation(0.5F, -18, 0.2F, 0, 0.45F, 0.09F));

        var arms = root.addOrReplaceChild("arms", CubeListBuilder.create(), PartPose.offset(0, PIVOT_Y, 0));
        arms.addOrReplaceChild("long_branch", CubeListBuilder.create()
                .texOffs(0, 44).addBox(-11, -1, -1, 20, 2, 2), PartPose.offsetAndRotation(0, -15.6F, -1.6F, 0, 0.06F, 0.1F));
        arms.addOrReplaceChild("short_branch", CubeListBuilder.create()
                .texOffs(0, 60).addBox(0, -1, -1, 9, 2, 2), PartPose.offsetAndRotation(1, -14.8F, 1.2F, 0, -0.3F, -0.42F));
        arms.addOrReplaceChild("lashing", CubeListBuilder.create()
                .texOffs(34, 16).addBox(-2, -2, -2.5F, 4, 4, 5), PartPose.offsetAndRotation(0, -15.4F, -0.4F, 0, 0, 0.1F));
        return LayerDefinition.create(mesh, 64, 64);
    }

    /** What a wound shows on. */
    Set<ModelPart> stones() {
        return body.getAllParts().collect(Collectors.toSet());
    }

    /** Leans the stack, in radians. The branches lag behind and swing a little further. */
    public void wobble(float pitch, float roll) {
        post.xRot = body.xRot = pitch;
        post.zRot = body.zRot = roll;
        arms.xRot = pitch * 1.15F;
        arms.zRot = roll * 1.15F;
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
    }

    @Override
    public ModelPart root() {
        return root;
    }
}

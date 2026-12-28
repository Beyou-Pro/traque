package dev.wyverncraft.client.hub;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.client.hub.RegisterTownsfolkLooksEvent.Look;
import dev.wyverncraft.client.hub.social.ClientWrestling;
import dev.wyverncraft.hub.folk.Townsfolk;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.resources.ResourceLocation;

/** The body of a player, with the {@link RegisterTownsfolkLooksEvent look} of a role. */
final class TownsfolkModel extends HumanoidModel<Townsfolk> {
    /** For a role that wears nothing of its own. */
    static final ModelLayerLocation PLAIN = new ModelLayerLocation(Wyverncraft.id("townsfolk"), "main");
    static final Look NO_LOOK = new Look(root -> {}, body -> {});

    private final Look look;

    TownsfolkModel(ModelPart root, Look look) {
        super(root);
        this.look = look;
    }

    static ModelLayerLocation layer(ResourceLocation role) {
        return new ModelLayerLocation(role.withPrefix("townsfolk/"), "main");
    }

    static LayerDefinition create(Look look) {
        var mesh = createMesh(CubeDeformation.NONE, 0);
        look.parts().accept(mesh.getRoot());
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(Townsfolk one, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        super.setupAnim(one, limbSwing, limbSwingAmount, age, headYaw, headPitch);
        look.pose().accept(this);
        ClientWrestling.pose(one, this);
    }
}

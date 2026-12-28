package dev.wyverncraft.client.hub;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.client.hub.social.ClientWrestling;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.hub.folk.Townsfolk;
import dev.wyverncraft.hub.folk.rules.Role;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** The body of a player, with what shows the trade from afar. The boxes match tools/make_townsfolk.py, which paints them. */
final class TownsfolkModel extends HumanoidModel<Townsfolk> {
    private static final CubeDeformation WIDER = new CubeDeformation(0.3f);

    TownsfolkModel(ModelPart root) {
        super(root);
    }

    static ModelLayerLocation layer(Role role) {
        return new ModelLayerLocation(Wyverncraft.id("townsfolk"), Names.of(role));
    }

    static LayerDefinition create(Role role) {
        var mesh = createMesh(CubeDeformation.NONE, 0);
        var root = mesh.getRoot();
        PartDefinition head = root.getChild("head"), body = root.getChild("body"), hand = root.getChild("right_arm");
        switch (role) {
            case SMITH -> {
                add(body, "apron", 0, 32, -4.5f, 1, -3, 9, 14, 1);
                add(head, "beard", 20, 32, -3, -2.5f, -5, 6, 5, 1);
                add(hand, "handle", 20, 38, -1.5f, 8.5f, -8, 1, 1, 11);
                add(hand, "hammer", 44, 32, -2.5f, 6, -11, 3, 6, 3);
            }
            case MERCHANT -> {
                add(head, "hood_tip", 44, 32, -3, -7.5f, 4, 6, 6, 3);
                body.addOrReplaceChild("cape", CubeListBuilder.create().texOffs(0, 48).addBox(-5, -0.5f, -3, 10, 5, 6, WIDER), PartPose.ZERO);
                add(body, "satchel", 32, 48, 3, 9, -3.5f, 3, 6, 7);
            }
            case COOK -> {
                add(body, "apron", 0, 32, -4.5f, 2, -3, 9, 14, 1);
                add(head, "knot", 20, 32, -2, -5, 4.5f, 4, 4, 2);
                add(hand, "handle", 20, 38, -1.5f, 8.5f, -8, 1, 1, 10);
                add(hand, "ladle", 44, 32, -2.5f, 8.5f, -11, 3, 2, 3);
            }
            case ANGLER -> {
                add(head, "crown", 0, 32, -4.5f, -10, -4.5f, 9, 4, 9);
                add(head, "brim", 0, 46, -8, -6.5f, -8, 16, 1, 16);
            }
            case CHAMPION -> {
                root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(20, 32).addBox(-5, 0, -2.5f, 10, 12, 5), PartPose.ZERO);
                root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(0, 32).addBox(-4, -2.5f, -2.5f, 5, 13, 5, WIDER), PartPose.offset(-6, 2, 0));
                root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(0, 32).mirror().addBox(-1, -2.5f, -2.5f, 5, 13, 5, WIDER),
                        PartPose.offset(6, 2, 0));
            }
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    private static void add(PartDefinition to, String name, int u, int v, float x, float y, float z, int width, int height, int depth) {
        to.addOrReplaceChild(name, CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, width, height, depth), PartPose.ZERO);
    }

    @Override
    public void setupAnim(Townsfolk one, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        super.setupAnim(one, limbSwing, limbSwingAmount, age, headYaw, headPitch);
        switch (one.role()) {
            // What they hold is lifted a little.
            case SMITH, COOK -> rightArm.xRot -= 0.35f;
            case CHAMPION -> {
                rightArm.zRot += 0.2f;
                leftArm.zRot -= 0.2f;
            }
            default -> {}
        }
        ClientWrestling.pose(one, this);
    }
}

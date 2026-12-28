package dev.wyverncraft.client.hub;

import dev.wyverncraft.hub.folk.Roles;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** What shows the trade of our own townsfolk. The boxes match tools/make_townsfolk.py, which paints them. */
final class OwnLooks {
    private static final CubeDeformation WIDER = new CubeDeformation(0.3f);

    private OwnLooks() {}

    static void register(RegisterTownsfolkLooksEvent event) {
        event.register(Roles.SMITH.getId(), root -> {
            add(root.getChild("body"), "apron", 0, 32, -4.5f, 1, -3, 9, 14, 1);
            add(root.getChild("head"), "beard", 20, 32, -3, -2.5f, -5, 6, 5, 1);
            PartDefinition hand = root.getChild("right_arm");
            add(hand, "handle", 20, 38, -1.5f, 8.5f, -8, 1, 1, 11);
            add(hand, "hammer", 44, 32, -2.5f, 6, -11, 3, 6, 3);
        }, OwnLooks::lift);
        event.register(Roles.MERCHANT.getId(), root -> {
            add(root.getChild("head"), "hood_tip", 44, 32, -3, -7.5f, 4, 6, 6, 3);
            PartDefinition body = root.getChild("body");
            body.addOrReplaceChild("cape", CubeListBuilder.create().texOffs(0, 48).addBox(-5, -0.5f, -3, 10, 5, 6, WIDER), PartPose.ZERO);
            add(body, "satchel", 32, 48, 3, 9, -3.5f, 3, 6, 7);
        });
        event.register(Roles.COOK.getId(), root -> {
            add(root.getChild("body"), "apron", 0, 32, -4.5f, 2, -3, 9, 14, 1);
            add(root.getChild("head"), "knot", 20, 32, -2, -5, 4.5f, 4, 4, 2);
            PartDefinition hand = root.getChild("right_arm");
            add(hand, "handle", 20, 38, -1.5f, 8.5f, -8, 1, 1, 10);
            add(hand, "ladle", 44, 32, -2.5f, 8.5f, -11, 3, 2, 3);
        }, OwnLooks::lift);
        event.register(Roles.ANGLER.getId(), root -> {
            add(root.getChild("head"), "crown", 0, 32, -4.5f, -10, -4.5f, 9, 4, 9);
            add(root.getChild("head"), "brim", 0, 46, -8, -6.5f, -8, 16, 1, 16);
        });
        event.register(Roles.CHAMPION.getId(), root -> {
            root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(20, 32).addBox(-5, 0, -2.5f, 10, 12, 5), PartPose.ZERO);
            root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(0, 32).addBox(-4, -2.5f, -2.5f, 5, 13, 5, WIDER), PartPose.offset(-6, 2, 0));
            root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(0, 32).mirror().addBox(-1, -2.5f, -2.5f, 5, 13, 5, WIDER),
                    PartPose.offset(6, 2, 0));
        }, body -> {
            body.rightArm.zRot += 0.2f;
            body.leftArm.zRot -= 0.2f;
        });
    }

    /** What they hold is lifted a little. */
    private static void lift(HumanoidModel<?> body) {
        body.rightArm.xRot -= 0.35f;
    }

    private static void add(PartDefinition to, String name, int u, int v, float x, float y, float z, int width, int height, int depth) {
        to.addOrReplaceChild(name, CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, width, height, depth), PartPose.ZERO);
    }
}

package dev.wyverncraft.beast;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.BeastPart.Box;
import dev.wyverncraft.beast.rules.BeastThought;
import dev.wyverncraft.beast.rules.BodyPart;
import dev.wyverncraft.beast.rules.GalevoltMove;

/** What a Galevolt is made of. The bones are those of tools/make_galevolt.py. */
public final class GalevoltBody {
    public static final BodyPart WING = new BodyPart("wing");
    /** One horn, the blades of the wings and the end of the tail can go. */
    public static final BeastPart
            HEAD = BeastPart.breaking("head", BodyPart.HEAD, 0, 150)
                    .boxes(new Box(1.7f, 1.5f, "head", 0, 0, -5), new Box(1.3f, 1.2f, "head", 0, 1, -14))
                    .loses("horn_left_end", "mandible_right_end").bares("horn_left_broken"),
            BODY = BeastPart.solid("body", BodyPart.BODY, BeastPart.CENTRE)
                    .boxes(new Box(2.1f, 2.5f, "chest", 0, 2, -11), new Box(1.5f, 1.6f, "neck_0", 0, 0, -7), new Box(1.4f, 1.5f, "neck_1", 0, 0, -7), new Box(1.8f, 2.1f, "spine_1", 0, 1, -9),
                            new Box(1.8f, 2, "pelvis", 0, 0, 1)),
            LEFT_WING = wing("left", 1, 290), RIGHT_WING = wing("right", -1, 70), LEFT_LEG = leg("left", 230), RIGHT_LEG = leg("right", 130),
            TAIL = BeastPart.breaking("tail", BodyPart.TAIL, 180, 150)
                    .boxes(new Box(1.4f, 1.1f, "tail_4", 0, 0, 5).onceBroken("tail_3", 0, 0, 7), new Box(1.5f, 1.5f, "tail_0", 0, 0, 5), new Box(1.5f, 1.3f, "tail_2", 0, 0, 4),
                            new Box(1.4f, 1.1f, "tail_6", 0, 0, 5).onceBroken("tail_3", 0, 0, 3))
                    .loses("tail_4").bares("tail_stump").falls(Beasts.GALEVOLT_TAIL, "tail_4", 0, 0, 16, "tail_cut");

    public static final BeastSpecies<GalevoltMove, BeastThought> SPECIES = BeastSpecies
            .of(Wyverncraft.id("galevolt"), GalevoltMove.values(), new BeastThought[0], GalevoltPoses.POSES)
            .height(6.3f, 7, 8, 64)
            .parts(HEAD, BODY, LEFT_WING, RIGHT_WING, LEFT_LEG, RIGHT_LEG, TAIL)
            .turns(5, 7).comes(5, 14).shoulder(3.5).body(4, 60 * 20)
            .build();

    private GalevoltBody() {}

    private static BeastPart wing(String side, int out, float angle) {
        return BeastPart.breaking(side + "_wing", WING, angle, 130)
                .boxes(new Box(1.4f, 1.5f, side + "_wrist", 0, -1, 0), new Box(1.5f, 1.5f, side + "_shoulder", out * 13, 0, 0), new Box(1.4f, 1.4f, side + "_elbow", out * 13, 0, 2),
                        new Box(1.8f, 1.4f, side + "_wrist", out * 19, 0, 5), new Box(1.5f, 1.2f, side + "_wrist", out * 37, 0, 4).onceBroken(side + "_wrist", out * 30, 0, 12))
                .loses(side + "_talon").bares(side + "_talon_broken");
    }

    private static BeastPart leg(String side, float angle) {
        return BeastPart.solid(side + "_leg", BodyPart.LEG, angle)
                .boxes(new Box(1.3f, 1.7f, side + "_knee", 0, 5, 0), new Box(1.5f, 1.7f, side + "_hip", 0, 5, 0), new Box(1.2f, 1, side + "_foot", 0, -1, -2));
    }
}

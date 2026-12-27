package dev.wyverncraft.beast.rules;

/**
 * What a hunter can choose to aim at on a beast with two legs and a tail. The order is the one sent to clients: add at the end.
 * How each one lets damage through is the business of its {@link BodyPart}.
 */
public enum BeastPart {
    HEAD(BodyPart.HEAD), BODY(BodyPart.BODY), LEFT_LEG(BodyPart.LEG), RIGHT_LEG(BodyPart.LEG), TAIL(BodyPart.TAIL);

    private final BodyPart kind;

    BeastPart(BodyPart kind) {
        this.kind = kind;
    }

    public BodyPart kind() {
        return kind;
    }

    public boolean isLeg() {
        return kind == BodyPart.LEG;
    }
}

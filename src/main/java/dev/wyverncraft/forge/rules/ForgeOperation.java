package dev.wyverncraft.forge.rules;

/** What the forge does with the materials. */
public enum ForgeOperation {
    /** Makes something new. */
    CRAFT,
    /** Turns one item into another, that keeps what belonged to it. */
    TRANSFORM,
    /** Buys the next level of the {@link dev.wyverncraft.armour.rules.Reinforcement} of one item, with points of material. */
    REINFORCE
}

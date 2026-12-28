package dev.wyverncraft.hub.rules;

/**
 * How often a village wants a guild. Some have no room for it: about one in two gets one in the end. Streets differ from one kind of village to another,
 * so each has its own number. {@code VillageGuildGameTests} counts them.
 */
public enum GuildOdds {
    PLAINS(0.6), DESERT(1), SAVANNA(0.9), SNOWY(0.57), TAIGA(0.57);

    private final double wanted;

    GuildOdds(double wanted) {
        this.wanted = wanted;
    }

    /** @param luck from 0 to 1, always the same for the same village */
    public boolean isWanted(double luck) {
        return luck < wanted;
    }
}

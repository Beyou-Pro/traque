package dev.wyverncraft.client;

import dev.wyverncraft.damage.rules.Sharpness;

/** The colour of each level of an edge, wherever it is shown. No game class here: the server uses it too. */
public final class SharpnessColors {
    private SharpnessColors() {}

    /** Red, green and blue, without opacity. Neighbours also differ in brightness, not only in hue. */
    public static int of(Sharpness level) {
        return switch (level) {
            case RED -> 0xD42A3C;
            case ORANGE -> 0xFF9632;
            case YELLOW -> 0xFFE94A;
            case GREEN -> 0x52D05C;
            case BLUE -> 0x3F7DF6;
            case WHITE -> 0xF2F6FF;
        };
    }

    /** @param amount 0 for black, 1 for the colour itself */
    static int shade(int rgb, float amount) {
        return (int) ((rgb >> 16 & 255) * amount) << 16 | (int) ((rgb >> 8 & 255) * amount) << 8 | (int) ((rgb & 255) * amount);
    }
}

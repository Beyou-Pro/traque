package dev.wyverncraft.client;

import dev.wyverncraft.damage.rules.Element;

/** The colour of each element, wherever it is shown. */
public final class ElementColors {
    private ElementColors() {}

    /** Red, green and blue, without opacity. */
    public static int of(Element element) {
        return switch (element) {
            case FIRE -> 0xFF5A36;
            case WATER -> 0x4A90FF;
            case THUNDER -> 0xF2FF4D;
            case ICE -> 0xA6F1FF;
            case VOID -> 0xBE74FF;
        };
    }
}

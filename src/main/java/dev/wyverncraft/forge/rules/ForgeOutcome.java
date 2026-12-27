package dev.wyverncraft.forge.rules;

/** What came out of an order. Anything but {@link #DONE} changed nothing. */
public enum ForgeOutcome {
    DONE,
    /** The recipe is gone, or the order makes no sense. */
    UNKNOWN,
    LOCKED,
    /** Nothing, or nothing right, was chosen to be worked on. */
    NO_TARGET,
    MISSING,
    FULL,
    AT_HIGHEST,
    /** The jewels in place have no room in the result. */
    JEWELS,
    /** The jewel does not go in that socket, or the socket is taken. */
    SOCKET
}

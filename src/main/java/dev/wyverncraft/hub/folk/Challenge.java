package dev.wyverncraft.hub.folk;

import net.minecraft.server.level.ServerPlayer;

/** What a right click on the champion does, on the server. Given once to {@link Townsfolk#onChallenge}, when the mod loads. */
@FunctionalInterface
public interface Challenge {
    void begin(ServerPlayer hunter, Townsfolk champion);
}

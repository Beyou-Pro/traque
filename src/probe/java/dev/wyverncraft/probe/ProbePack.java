package dev.wyverncraft.probe;

import dev.wyverncraft.Wyverncraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/** Data that only the tests need, in files that the mod has too: beside them, one of the two would hide the other. */
@EventBusSubscriber(modid = Wyverncraft.ID)
final class ProbePack {
    private ProbePack() {}

    @SubscribeEvent
    static void onFindPacks(AddPackFindersEvent event) {
        event.addPackFinders(Wyverncraft.id("probe_pack"), PackType.SERVER_DATA, Component.literal("Wyverncraft tests"), PackSource.BUILT_IN, true, Pack.Position.TOP);
    }
}

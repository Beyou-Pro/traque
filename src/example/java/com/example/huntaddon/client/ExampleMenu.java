package com.example.huntaddon.client;

import com.example.huntaddon.HuntAddon;
import dev.wyverncraft.api.client.HunterMenuEvent;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/** A line in the menu of the hunter. */
@EventBusSubscriber(modid = HuntAddon.ID, value = Dist.CLIENT)
final class ExampleMenu {
    private ExampleMenu() {}

    @SubscribeEvent
    static void onMenu(HunterMenuEvent event) {
        event.add(new HunterMenuEvent.Entry(HunterMenuEvent.Category.HUNT, HuntAddon.id("advancements"), () -> Items.KNOWLEDGE_BOOK, null, () -> true,
                menu -> menu.getMinecraft().setScreen(new AdvancementsScreen(menu.getMinecraft().player.connection.getAdvancements(), menu))));
    }
}

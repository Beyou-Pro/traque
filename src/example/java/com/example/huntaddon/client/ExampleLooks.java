package com.example.huntaddon.client;

import com.example.huntaddon.ExampleWeapons;
import com.example.huntaddon.HuntAddon;
import dev.wyverncraft.api.client.RegisterWeaponLooksEvent;
import dev.wyverncraft.api.client.WeaponLook;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/** The mauls borrow the moves of the greatsword. Your own would be in assets/huntaddon/player_animations. */
@EventBusSubscriber(modid = HuntAddon.ID, value = Dist.CLIENT)
final class ExampleLooks {
    private ExampleLooks() {}

    @SubscribeEvent
    static void onRegister(RegisterWeaponLooksEvent event) {
        event.register(ExampleWeapons.MAUL, new WeaponLook()
                .move("swing", borrowed("sweep"), 3).move("slam", borrowed("cleave_heavy"), 3)
                .move("wind_up", borrowed("charge_fall"), 5).move("crush", borrowed("cleave_fall"), 2).shake("crush", 1.6f)
                .onBack(0.5f, 6.5f, 4.6f, 34, 0));
    }

    private static ResourceLocation borrowed(String animation) {
        return ResourceLocation.fromNamespaceAndPath("wyverncraft", "great_sword_" + animation);
    }
}

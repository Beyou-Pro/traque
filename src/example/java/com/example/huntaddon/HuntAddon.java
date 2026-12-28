package com.example.huntaddon;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

/** An addon of Wyverncraft, written with nothing but what docs/guide/15-addons.md promises. */
@Mod(HuntAddon.ID)
public final class HuntAddon {
    public static final String ID = "huntaddon";

    public HuntAddon(IEventBus modBus) {
        ExampleArmour.register(modBus);
        ExampleWeapons.register(modBus);
        ExampleBeasts.register(modBus);
        ExampleTown.register(modBus);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }
}

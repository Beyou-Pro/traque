package com.example.huntaddon.probe;

import com.example.huntaddon.HuntAddon;
import dev.wyverncraft.Wyverncraft;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(HuntAddon.ID)
@PrefixGameTestTemplate(false)
public final class AddonGameTests {
    @GameTest(templateNamespace = Wyverncraft.ID, template = "room")
    public static void theAddonIsAModOfItsOwn(GameTestHelper helper) {
        helper.assertTrue(ModList.get().isLoaded(HuntAddon.ID), "The addon is not loaded");
        helper.succeed();
    }
}

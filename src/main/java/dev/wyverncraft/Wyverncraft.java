package dev.wyverncraft;

import com.mojang.logging.LogUtils;
import dev.wyverncraft.admin.AdminSword;
import dev.wyverncraft.ailment.Ailments;
import dev.wyverncraft.api.HunterTabs;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.beast.Beasts;
import dev.wyverncraft.beast.WoundConfig;
import dev.wyverncraft.beast.baton.BeastBaton;
import dev.wyverncraft.beast.GalevoltConfig;
import dev.wyverncraft.bestiary.Bestiary;
import dev.wyverncraft.content.Greatswords;
import dev.wyverncraft.content.Hammers;
import dev.wyverncraft.content.HunterArmour;
import dev.wyverncraft.content.Jewels;
import dev.wyverncraft.content.Supplies;
import dev.wyverncraft.content.Talismans;
import dev.wyverncraft.damage.Weapons;
import dev.wyverncraft.damage.Zones;
import dev.wyverncraft.dummy.TrainingDummies;
import dev.wyverncraft.forge.Forge;
import dev.wyverncraft.harm.Bleeding;
import dev.wyverncraft.harm.HarmProfiles;
import dev.wyverncraft.hub.folk.Folk;
import dev.wyverncraft.hub.social.Social;
import dev.wyverncraft.hunt.Board;
import dev.wyverncraft.hunt.HunterPoints;
import dev.wyverncraft.net.WyverncraftNetwork;
import dev.wyverncraft.vitals.Health;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

@Mod(Wyverncraft.ID)
public final class Wyverncraft {
    public static final String ID = "wyverncraft";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Wyverncraft(IEventBus modBus, ModContainer mod) {
        Weapons.register(modBus);
        Armour.register(modBus);
        HunterTabs.register(modBus);
        // The creative tabs show them in this order.
        Greatswords.register(modBus);
        Hammers.register(modBus);
        Supplies.register(modBus);
        HunterArmour.register(modBus);
        Talismans.register(modBus);
        Jewels.register(modBus);
        HunterData.register(modBus);
        TrainingDummies.register(modBus);
        Forge.register(modBus);
        Beasts.register(modBus);
        BeastBaton.register(modBus);
        AdminSword.register(modBus);
        GalevoltConfig.install(mod);
        Bleeding.register(modBus);
        Ailments.register(modBus, mod);
        WoundConfig.install(mod);
        Board.register(modBus);
        Folk.register(modBus);
        Social.register(modBus);
        Bestiary.register(modBus);
        modBus.addListener(WyverncraftNetwork::register);
        modBus.addListener(Zones::register);
        modBus.addListener(HarmProfiles::register);
        modBus.addListener(HunterPoints::register);
        modBus.addListener(Health::giveBase);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }
}

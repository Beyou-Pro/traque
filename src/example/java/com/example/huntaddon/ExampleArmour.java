package com.example.huntaddon;

import dev.wyverncraft.api.ArmourPieces;
import dev.wyverncraft.api.ArmourSetBuilder;
import dev.wyverncraft.api.ArmourSetBuilder.Piece;
import dev.wyverncraft.api.HunterItems;
import dev.wyverncraft.api.HunterTabs;
import dev.wyverncraft.armour.Skills;
import dev.wyverncraft.armour.rules.Condition;
import dev.wyverncraft.armour.rules.SkillFamily;
import dev.wyverncraft.armour.rules.SkillParameter;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.vitals.SupplyItem;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.UseAnim;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.Map;

/** A set with its own look, a talisman, a jewel, a drink, and a skill that does something new. */
public final class ExampleArmour {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HuntAddon.ID);

    /** What our skill changes, and when it does more. What each level gives is in data/huntaddon/wyverncraft/skill/bramble.json. */
    public static final SkillParameter THORNS = SkillParameter.sum("huntaddon:thorns", 0, 100);
    public static final Condition WARMED = Condition.timed("huntaddon:warmed");
    private static final ResourceLocation BRAMBLE = HuntAddon.id("bramble");

    /** Its shape is geometry/armour/bramble.json, and its bonus data/huntaddon/wyverncraft/armour_set/bramble.json. */
    public static final ArmourPieces SET = new ArmourSetBuilder(ITEMS, "bramble").rarity(3).defence(8, 12, 7, 9, 7)
            .resistances(Map.of(Element.FIRE, -4, Element.WATER, 2)).skill(Piece.CHESTPLATE, BRAMBLE, 1).sockets(1, 2, 1, 1, 0)
            .reinforcement(1, 20, 60).register();

    public static final DeferredItem<Item> TALISMAN = HunterItems.talisman(ITEMS, "bramble_talisman", 2, BRAMBLE, 1);
    public static final DeferredItem<Item> JEWEL = HunterItems.jewel(ITEMS, "bramble_jewel", SkillFamily.ARMOUR, 2, BRAMBLE, 1);
    public static final DeferredItem<Item> TEA = ITEMS.registerItem("nettle_tea", properties -> new SupplyItem(properties, UseAnim.DRINK,
            player -> true, player -> Skills.begin(player, WARMED), Component.translatable("tooltip.huntaddon.nettle_tea")));

    private ExampleArmour() {}

    static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(ExampleArmour::fillCreativeTab);
        NeoForge.EVENT_BUS.addListener(ExampleArmour::onHurt);
    }

    private static void fillCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == HunterTabs.ARMOUR) {
            SET.all().forEach(event::accept);
            event.accept(TALISMAN);
        } else if (event.getTabKey() == HunterTabs.JEWELS) {
            event.accept(JEWEL);
        } else if (event.getTabKey() == HunterTabs.ITEMS) {
            event.accept(TEA);
        }
    }

    /** The effect itself: Wyverncraft adds up the levels, and only this knows what they mean. */
    private static void onHurt(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof Player player && event.getSource().getDirectEntity() instanceof LivingEntity attacker
                && !event.getSource().is(DamageTypes.THORNS)) {
            float thorns = Skills.value(player, THORNS);
            if (thorns > 0) {
                attacker.hurt(player.damageSources().thorns(player), thorns);
            }
        }
    }
}

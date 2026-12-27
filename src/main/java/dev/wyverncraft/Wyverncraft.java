package dev.wyverncraft;

import com.mojang.logging.LogUtils;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.ArmourItem;
import dev.wyverncraft.armour.BeltItem;
import dev.wyverncraft.armour.rules.ArmourPiece;
import dev.wyverncraft.armour.rules.Jewel;
import dev.wyverncraft.armour.rules.Reinforcement;
import dev.wyverncraft.armour.rules.SkillFamily;
import dev.wyverncraft.armour.rules.SkillTimers;
import dev.wyverncraft.armour.rules.Socket;
import dev.wyverncraft.beast.Beasts;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.Swing;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.combat.rules.Stamina;
import dev.wyverncraft.damage.GreatswordItem;
import dev.wyverncraft.damage.Weapons;
import dev.wyverncraft.damage.WhetstoneItem;
import dev.wyverncraft.damage.Zones;
import dev.wyverncraft.damage.rules.Edge;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.damage.rules.PhysicalType;
import dev.wyverncraft.damage.rules.WeaponStats;
import dev.wyverncraft.dummy.TrainingDummies;
import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.forge.Forge;
import dev.wyverncraft.harm.HarmProfiles;
import dev.wyverncraft.net.WyverncraftNetwork;
import dev.wyverncraft.vitals.Health;
import dev.wyverncraft.vitals.Recovery;
import dev.wyverncraft.vitals.SupplyItem;
import dev.wyverncraft.vitals.rules.Vitals;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.slf4j.Logger;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

@Mod(Wyverncraft.ID)
public final class Wyverncraft {
    public static final String ID = "wyverncraft";
    public static final Logger LOGGER = LogUtils.getLogger();

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ID);

    /** The skills of our own items. What they do is in {@code data/wyverncraft/wyverncraft/skill}. */
    private static final String ATTACK = ID + ":attack", KEEN_EYE = ID + ":keen_eye", LASTING_EDGE = ID + ":lasting_edge", CONSTITUTION = ID + ":constitution",
            STAMINA_REGENERATION = ID + ":stamina_regeneration";

    /** Edge of the weapons that give up some strength for an element. */
    private static final Edge ELEMENTAL_EDGE = new Edge(List.of(30, 30, 40, 40, 20));

    public static final DeferredItem<Item> HUNTERS_GREATSWORD = greatsword("hunters_greatsword", Weapons.ORDINARY, Edge.ORDINARY, Map.of(ATTACK, 1));
    public static final DeferredItem<Item> EMBER_GREATSWORD = greatsword("ember_greatsword", Element.FIRE);
    public static final DeferredItem<Item> TIDE_GREATSWORD = greatsword("tide_greatsword", Element.WATER);
    public static final DeferredItem<Item> STORM_GREATSWORD = greatsword("storm_greatsword", Element.THUNDER);
    public static final DeferredItem<Item> FROST_GREATSWORD = greatsword("frost_greatsword", Element.ICE);
    public static final DeferredItem<Item> VOID_GREATSWORD = greatsword("void_greatsword", Element.VOID);
    public static final DeferredItem<Item> KEEN_GREATSWORD = greatsword("keen_greatsword",
            new WeaponStats(90, PhysicalType.SEVERING, Optional.empty(), 40), new Edge(List.of(20, 20, 30, 30, 30, 30)), Map.of(ATTACK, 1, LASTING_EDGE, 1));
    public static final List<DeferredItem<Item>> GREATSWORDS = List.of(HUNTERS_GREATSWORD, EMBER_GREATSWORD, TIDE_GREATSWORD,
            STORM_GREATSWORD, FROST_GREATSWORD, VOID_GREATSWORD, KEEN_GREATSWORD);
    public static final DeferredItem<Item> WHETSTONE =
            ITEMS.registerItem("whetstone", properties -> new WhetstoneItem(properties.stacksTo(1)));

    public static final DeferredItem<Item> HUNTING_RATION = ITEMS.registerItem("hunting_ration", SupplyItem::ration);
    public static final DeferredItem<Item> HUNTING_POTION =
            ITEMS.registerItem("hunting_potion", properties -> SupplyItem.potion(properties.stacksTo(10), 35));
    public static final DeferredItem<Item> CAMP_MEAL =
            ITEMS.registerItem("camp_meal", properties -> SupplyItem.meal(properties.stacksTo(4), 50));
    public static final DeferredItem<Item> HEARTY_MEAL =
            ITEMS.registerItem("hearty_meal", properties -> SupplyItem.meal(properties.stacksTo(4), 70));
    public static final List<DeferredItem<Item>> SUPPLIES = List.of(HUNTING_RATION, HUNTING_POTION, CAMP_MEAL, HEARTY_MEAL);

    /** First armour: a coat of leather and cloth under a few plates. Warm, but it burns, and the iron draws the lightning. */
    private static final Map<Element, Integer> WAYFARER = Map.of(Element.FIRE, -2, Element.WATER, 2, Element.THUNDER, -1, Element.ICE, 3);
    private static final Reinforcement WAYFARER_REINFORCEMENT = new Reinforcement(1, List.of(10, 30, 60));
    private static final ResourceLocation WAYFARER_LOOK = id("textures/entity/armour/wayfarer.png");
    public static final DeferredItem<Item> WAYFARER_HELMET = armour("wayfarer_helmet", ArmorItem.Type.HELMET, "helmet", 7, Map.of());
    public static final DeferredItem<Item> WAYFARER_CHESTPLATE = armour("wayfarer_chestplate", ArmorItem.Type.CHESTPLATE, "chest", 10, Map.of(CONSTITUTION, 1));
    public static final DeferredItem<Item> WAYFARER_BELT = ITEMS.registerItem("wayfarer_belt",
            properties -> new BeltItem(WAYFARER_LOOK, wayfarer(properties, 6, Map.of(), new Socket(SkillFamily.ARMOUR, 1))));
    public static final DeferredItem<Item> WAYFARER_LEGGINGS = armour("wayfarer_leggings", ArmorItem.Type.LEGGINGS, "leggings", 8, Map.of());
    public static final DeferredItem<Item> WAYFARER_BOOTS = armour("wayfarer_boots", ArmorItem.Type.BOOTS, "boots", 6, Map.of(STAMINA_REGENERATION, 1));
    /** Of 0.8.0 and 0.9.0, when the hands had a slot. Nobody makes them any more, but the old ones take the place of the boots. */
    public static final DeferredItem<Item> WAYFARER_GLOVES = armour("wayfarer_gloves", ArmorItem.Type.BOOTS, "gloves", 6, Map.of());
    public static final List<DeferredItem<Item>> ARMOUR =
            List.of(WAYFARER_HELMET, WAYFARER_CHESTPLATE, WAYFARER_BELT, WAYFARER_LEGGINGS, WAYFARER_BOOTS, WAYFARER_GLOVES);

    public static final DeferredItem<Item> HUNTERS_TALISMAN = talisman("hunters_talisman", Map.of(CONSTITUTION, 1));
    public static final DeferredItem<Item> HUNTERS_TALISMAN_II = talisman("hunters_talisman_ii", Map.of(CONSTITUTION, 2));
    public static final List<DeferredItem<Item>> TALISMANS = List.of(HUNTERS_TALISMAN, HUNTERS_TALISMAN_II);

    public static final DeferredItem<Item> KEEN_EYE_JEWEL = jewel("keen_eye_jewel", SkillFamily.WEAPON, KEEN_EYE);
    public static final DeferredItem<Item> LASTING_EDGE_JEWEL = jewel("lasting_edge_jewel", SkillFamily.WEAPON, LASTING_EDGE);
    public static final DeferredItem<Item> CONSTITUTION_JEWEL = jewel("constitution_jewel", SkillFamily.ARMOUR, CONSTITUTION);
    public static final DeferredItem<Item> STAMINA_JEWEL = jewel("stamina_jewel", SkillFamily.ARMOUR, STAMINA_REGENERATION);
    public static final List<DeferredItem<Item>> JEWELS = List.of(KEEN_EYE_JEWEL, LASTING_EDGE_JEWEL, CONSTITUTION_JEWEL, STAMINA_JEWEL);

    /** What the player wears besides armour. Copied after a death only when the game keeps the inventory. */
    public static final Supplier<AttachmentType<Equipment>> EQUIPMENT =
            ATTACHMENTS.register("equipment", () -> AttachmentType.builder(Equipment::new).serialize(Equipment.SAVED).build());

    /** Back to full stamina after a death. */
    public static final Supplier<AttachmentType<CombatState>> COMBAT =
            ATTACHMENTS.register("combat", () -> AttachmentType.builder(() -> CombatState.INITIAL)
                    .serialize(Combat.SAVED, state -> !state.stamina().equals(Stamina.FULL)).build());

    /** Red health, meal and hunt. Lost at death. */
    public static final Supplier<AttachmentType<Vitals>> VITALS =
            ATTACHMENTS.register("vitals", () -> AttachmentType.builder(() -> Vitals.RESTED)
                    .serialize(Recovery.CODEC, vitals -> !vitals.equals(Vitals.RESTED)).build());

    /** Flat unit vector of the last roll, zero before the first one. Not saved. */
    public static final Supplier<AttachmentType<Vec3>> ROLL_DIRECTION =
            ATTACHMENTS.register("roll_direction", () -> AttachmentType.builder(() -> Vec3.ZERO).build());

    /** The last attack. Not saved. */
    public static final Supplier<AttachmentType<Swing>> SWING =
            ATTACHMENTS.register("swing", () -> AttachmentType.builder(() -> new Swing(0)).build());

    /** All that is worn, added up. Not saved: see {@link Armour#worn}. */
    public static final Supplier<AttachmentType<Armour.Known>> WORN =
            ATTACHMENTS.register("worn", () -> AttachmentType.builder(() -> Armour.Known.NOTHING).build());

    /** What the player earned for the skills that wait for it. Lost at death, and not saved. */
    public static final Supplier<AttachmentType<SkillTimers>> SKILL_TIMERS =
            ATTACHMENTS.register("skill_timers", () -> AttachmentType.builder(() -> SkillTimers.NONE).build());

    public Wyverncraft(IEventBus modBus) {
        Weapons.register(modBus);
        Armour.register(modBus);
        ITEMS.register(modBus);
        ATTACHMENTS.register(modBus);
        TrainingDummies.register(modBus);
        Forge.register(modBus);
        Beasts.register(modBus);
        modBus.addListener(WyverncraftNetwork::register);
        modBus.addListener(Zones::register);
        modBus.addListener(HarmProfiles::register);
        modBus.addListener(Health::giveBase);
        modBus.addListener(Wyverncraft::fillCreativeTabs);
    }

    private static DeferredItem<Item> greatsword(String name, Element element) {
        return greatsword(name, new WeaponStats(90, PhysicalType.SEVERING, Optional.of(new WeaponStats.Charge(element, 300)), 0), ELEMENTAL_EDGE,
                Map.of(ATTACK, 1));
    }

    private static DeferredItem<Item> greatsword(String name, WeaponStats stats, Edge edge, Map<String, Integer> skills) {
        var gives = new ArmourPiece(0, Map.of(), skills, Optional.empty(), List.of(), List.of(new Socket(SkillFamily.WEAPON, 1)));
        return ITEMS.registerItem(name, properties -> new GreatswordItem(properties.stacksTo(1)
                .component(Weapons.STATS, stats).component(Weapons.EDGE, edge).component(Armour.PIECE, gives)));
    }

    private static Item.Properties wayfarer(Item.Properties properties, int defence, Map<String, Integer> skills, Socket... sockets) {
        return properties.stacksTo(1).component(Armour.PIECE,
                new ArmourPiece(defence, WAYFARER, skills, Optional.of(id("wayfarer").toString()), List.of(), List.of(sockets)))
                .component(Armour.REINFORCEMENT, WAYFARER_REINFORCEMENT);
    }

    /** @param shape see {@link ArmourItem#shape} */
    private static DeferredItem<Item> armour(String name, ArmorItem.Type type, String shape, int defence, Map<String, Integer> skills) {
        return ITEMS.registerItem(name, properties -> new ArmourItem(type, shape, WAYFARER_LOOK, wayfarer(properties, defence, skills)));
    }

    private static DeferredItem<Item> talisman(String name, Map<String, Integer> skills) {
        return ITEMS.registerItem(name, properties -> new Item(properties.stacksTo(1)
                .component(Armour.PIECE, new ArmourPiece(0, Map.of(), skills, Optional.empty()))));
    }

    /** One level of one skill, for the smallest socket. */
    private static DeferredItem<Item> jewel(String name, SkillFamily kind, String skill) {
        return ITEMS.registerItem(name, properties -> new Item(properties.component(Armour.JEWEL, new Jewel(kind, 1, Map.of(skill, 1)))));
    }

    private static void fillCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            GREATSWORDS.forEach(event::accept);
            event.accept(WHETSTONE);
            ARMOUR.stream().filter(piece -> piece != WAYFARER_GLOVES).forEach(event::accept);
            TALISMANS.forEach(event::accept);
            JEWELS.forEach(event::accept);
        } else if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
            SUPPLIES.forEach(event::accept);
        }
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }
}

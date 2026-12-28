package dev.wyverncraft.beast;

import dev.wyverncraft.Wyverncraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.function.Supplier;

/** Everything the game has to know about the beasts, except their look. They appear by themselves too, see {@link BeastSpawning}. */
public final class Beasts {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Wyverncraft.ID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Wyverncraft.ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Wyverncraft.ID);

    public static final Supplier<EntityType<Corvalith>> CORVALITH = ENTITIES.register("corvalith",
            () -> EntityType.Builder.of(Corvalith::new, MobCategory.MONSTER)
                    .sized(2.2f, 4).eyeHeight(3.4f).clientTrackingRange(8)
                    .build("wyverncraft:corvalith"));
    public static final Supplier<EntityType<CorvalithTail>> CORVALITH_TAIL = ENTITIES.register("corvalith_tail",
            () -> EntityType.Builder.<CorvalithTail>of(CorvalithTail::new, MobCategory.MISC)
                    .sized(1.4f, 0.7f).fireImmune().clientTrackingRange(8)
                    .build("wyverncraft:corvalith_tail"));
    public static final Supplier<EntityType<BloodClaw>> BLOODCLAW = ENTITIES.register("bloodclaw",
            () -> EntityType.Builder.of(BloodClaw::new, MobCategory.MONSTER)
                    .sized(1.9f, 2.3f).eyeHeight(2).clientTrackingRange(8)
                    .build("wyverncraft:bloodclaw"));
    public static final Supplier<EntityType<SeveredPart>> BLOODCLAW_TAIL = ENTITIES.register("bloodclaw_tail",
            () -> EntityType.Builder.<SeveredPart>of(SeveredPart::new, MobCategory.MISC)
                    .sized(1.2f, 0.5f).fireImmune().clientTrackingRange(8)
                    .build("wyverncraft:bloodclaw_tail"));
    public static final Supplier<EntityType<Galevolt>> GALEVOLT = ENTITIES.register("galevolt",
            () -> EntityType.Builder.of(Galevolt::new, MobCategory.MONSTER)
                    .sized(3.2f, 4.5f).eyeHeight(4.2f).clientTrackingRange(12)
                    .build("wyverncraft:galevolt"));
    public static final Supplier<EntityType<SeveredPart>> GALEVOLT_TAIL = ENTITIES.register("galevolt_tail",
            () -> EntityType.Builder.<SeveredPart>of(SeveredPart::new, MobCategory.MISC)
                    .sized(2, 0.9f).fireImmune().clientTrackingRange(8)
                    .build("wyverncraft:galevolt_tail"));
    public static final DeferredItem<Item> CORVALITH_EGG = ITEMS.registerItem("corvalith_spawn_egg",
            properties -> new DeferredSpawnEggItem(CORVALITH, 0x322F58, 0x9C54E2, properties));
    public static final DeferredItem<Item> BLOODCLAW_EGG = ITEMS.registerItem("bloodclaw_spawn_egg",
            properties -> new DeferredSpawnEggItem(BLOODCLAW, 0x7A1418, 0xE8DCC0, properties));
    public static final DeferredItem<Item> GALEVOLT_EGG = ITEMS.registerItem("galevolt_spawn_egg",
            properties -> new DeferredSpawnEggItem(GALEVOLT, 0xD9A32B, 0x1D2A52, properties));

    /** What is left of a Corvalith, for the Forge. */
    public static final DeferredItem<Item> FEATHER = ITEMS.registerSimpleItem("corvalith_feather"), TALON = ITEMS.registerSimpleItem("corvalith_talon"),
            CREST_SHARD = ITEMS.registerSimpleItem("corvalith_crest_shard"), TAIL_CRYSTAL = ITEMS.registerSimpleItem("corvalith_tail_crystal");
    /** The same for a BloodClaw. */
    public static final DeferredItem<Item> HIDE = ITEMS.registerSimpleItem("bloodclaw_hide"), CLAW = ITEMS.registerSimpleItem("bloodclaw_claw"),
            FANG = ITEMS.registerSimpleItem("bloodclaw_fang"), TAIL_SPUR = ITEMS.registerSimpleItem("bloodclaw_tail_spur");
    /** The same for a Galevolt. */
    public static final DeferredItem<Item> PLATE = ITEMS.registerSimpleItem("galevolt_plate"), HORN = ITEMS.registerSimpleItem("galevolt_horn"),
            WING_TALON = ITEMS.registerSimpleItem("galevolt_talon"), FULGURITE_SHARD = ITEMS.registerSimpleItem("galevolt_fulgurite");
    public static final List<DeferredItem<Item>> MATERIALS = List.of(FEATHER, TALON, CREST_SHARD, TAIL_CRYSTAL, HIDE, CLAW, FANG, TAIL_SPUR,
            PLATE, HORN, WING_TALON, FULGURITE_SHARD);
    /** Without an item: only a Galevolt leaves it. */
    public static final DeferredBlock<Fulgurite> FULGURITE = BLOCKS.registerBlock("fulgurite", Fulgurite::new, Fulgurite.glass());

    private Beasts() {}

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent event) -> {
            event.put(CORVALITH.get(), Corvalith.createAttributes().build());
            event.put(BLOODCLAW.get(), BloodClaw.createAttributes().build());
            event.put(GALEVOLT.get(), Galevolt.createAttributes().build());
        });
        modBus.addListener(BeastSpawning::register);
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
                event.accept(CORVALITH_EGG);
                event.accept(BLOODCLAW_EGG);
                event.accept(GALEVOLT_EGG);
            } else if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
                MATERIALS.forEach(event::accept);
            }
        });
    }
}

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
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.function.Supplier;

/** Everything the game has to know about the beasts, except their look. They appear by themselves too, see {@link BeastSpawning}. */
public final class Beasts {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Wyverncraft.ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Wyverncraft.ID);

    public static final Supplier<EntityType<Corvalith>> CORVALITH = ENTITIES.register("corvalith",
            () -> EntityType.Builder.of(Corvalith::new, MobCategory.MONSTER)
                    .sized(2.2f, 4).eyeHeight(3.4f).clientTrackingRange(8)
                    .build("wyverncraft:corvalith"));
    public static final Supplier<EntityType<CorvalithTail>> CORVALITH_TAIL = ENTITIES.register("corvalith_tail",
            () -> EntityType.Builder.<CorvalithTail>of(CorvalithTail::new, MobCategory.MISC)
                    .sized(1.4f, 0.7f).fireImmune().clientTrackingRange(8)
                    .build("wyverncraft:corvalith_tail"));
    public static final DeferredItem<Item> CORVALITH_EGG = ITEMS.registerItem("corvalith_spawn_egg",
            properties -> new DeferredSpawnEggItem(CORVALITH, 0x322F58, 0x9C54E2, properties));

    /** What is left of a Corvalith, for the Forge. */
    public static final DeferredItem<Item> FEATHER = ITEMS.registerSimpleItem("corvalith_feather"), TALON = ITEMS.registerSimpleItem("corvalith_talon"),
            CREST_SHARD = ITEMS.registerSimpleItem("corvalith_crest_shard"), TAIL_CRYSTAL = ITEMS.registerSimpleItem("corvalith_tail_crystal");
    public static final List<DeferredItem<Item>> MATERIALS = List.of(FEATHER, TALON, CREST_SHARD, TAIL_CRYSTAL);

    private Beasts() {}

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent event) -> event.put(CORVALITH.get(), Corvalith.createAttributes().build()));
        modBus.addListener(BeastSpawning::register);
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
                event.accept(CORVALITH_EGG);
            } else if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
                MATERIALS.forEach(event::accept);
            }
        });
    }
}

package dev.wyverncraft.dummy;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.client.dummy.DamageNumbers;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/** Everything the game has to know about both dummies, except their look. */
public final class TrainingDummies {
    private static final String PROTOCOL = "3";
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Wyverncraft.ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Wyverncraft.ID);

    public static final Supplier<EntityType<TrainingDummy>> ENTITY = ENTITIES.register("training_dummy",
            () -> EntityType.Builder.of(TrainingDummy::new, MobCategory.MISC)
                    .sized(0.8f, 1.9f).eyeHeight(1.6f).fireImmune().clientTrackingRange(4)
                    .build("wyverncraft:training_dummy"));
    public static final DeferredItem<Item> ITEM = ITEMS.register("training_dummy",
            () -> new TrainingDummyItem(ENTITY, new Item.Properties().stacksTo(16)));

    public static final Supplier<EntityType<SparringDummy>> SPARRING = ENTITIES.register("sparring_dummy",
            () -> EntityType.Builder.of(SparringDummy::new, MobCategory.MISC)
                    .sized(1.2f, 2.6f).eyeHeight(2.2f).fireImmune().clientTrackingRange(4)
                    .build("wyverncraft:sparring_dummy"));
    public static final DeferredItem<Item> SPARRING_ITEM = ITEMS.register("sparring_dummy",
            () -> new TrainingDummyItem(SPARRING, new Item.Properties().stacksTo(16)));

    private TrainingDummies() {}

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent event) -> {
            event.put(ENTITY.get(), LivingEntity.createLivingAttributes().build());
            event.put(SPARRING.get(), LivingEntity.createLivingAttributes().build());
        });
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.COMBAT) {
                event.accept(ITEM);
                event.accept(SPARRING_ITEM);
            }
        });
        modBus.addListener(TrainingDummies::registerPackets);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, SparringDummy::onBlow);
    }

    /** The first lambda body only runs on clients, so a dedicated server never loads the client class. */
    private static void registerPackets(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(PROTOCOL);
        registrar.playToClient(DamageShown.TYPE, DamageShown.CODEC,
                (message, context) -> DamageNumbers.show(message));
        registrar.playToClient(SparringChanged.TYPE, SparringChanged.CODEC, (message, context) -> {
            if (context.player().level().getEntity(message.dummyId()) instanceof SparringDummy dummy) {
                dummy.follow(message);
            }
        });
    }
}

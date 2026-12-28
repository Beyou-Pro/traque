package dev.wyverncraft.bestiary;

import com.mojang.serialization.Codec;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.bestiary.rules.Observation;
import dev.wyverncraft.client.bestiary.ClientBestiary;
import dev.wyverncraft.hunt.HuntBook;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

/** The species that each player has watched long enough with the {@link BinocularsItem}. The server keeps them, the client gets a copy for the book. */
@EventBusSubscriber(modid = Wyverncraft.ID)
public final class Bestiary {
    private static final String PROTOCOL = "1";
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Wyverncraft.ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Wyverncraft.ID);

    public static final DeferredItem<Item> BOOK = ITEMS.registerItem("bestiary", BestiaryItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> BINOCULARS = ITEMS.registerItem("binoculars", BinocularsItem::new, new Item.Properties().stacksTo(1));

    /** The oldest first. By name: what an addon brought stays known if the addon comes back. */
    private static final Supplier<AttachmentType<List<ResourceLocation>>> KNOWN = ATTACHMENTS.register("bestiary",
            () -> AttachmentType.<List<ResourceLocation>>builder(() -> List.of()).serialize(ResourceLocation.CODEC.listOf(), known -> !known.isEmpty())
                    .copyOnDeath().build());
    /** What the player watches now. Not saved. Each side counts its own, only the server's gives anything. */
    static final Supplier<AttachmentType<Observation>> OBSERVATION =
            ATTACHMENTS.register("observation", () -> AttachmentType.builder(() -> Observation.NONE).build());

    private Bestiary() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        ATTACHMENTS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
                event.accept(BINOCULARS);
                event.accept(BOOK);
            }
        });
        // The client lambda body only runs on clients.
        modBus.addListener((RegisterPayloadHandlersEvent event) -> event.registrar(PROTOCOL)
                .playToClient(BestiaryChanged.TYPE, BestiaryChanged.CODEC, (message, context) -> ClientBestiary.follow(message)));
    }

    /** Server side. */
    public static boolean knows(ServerPlayer player, EntityType<?> species) {
        return player.getData(KNOWN).contains(BuiltInRegistries.ENTITY_TYPE.getKey(species));
    }

    /** Writes this species in the bestiary of the player. Nothing happens when it is already there. */
    public static void discover(ServerPlayer player, EntityType<?> species) {
        if (knows(player, species)) {
            return;
        }
        player.setData(KNOWN, Stream.concat(player.getData(KNOWN).stream(), Stream.of(BuiltInRegistries.ENTITY_TYPE.getKey(species))).toList());
        tell(player);
        player.displayClientMessage(Component.translatable("message.wyverncraft.bestiary_new", species.getDescription()), true);
        player.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5f, 1.4f);
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            tell(player);
        }
    }

    /** After {@code /reload}: the materials may be others. */
    @SubscribeEvent
    static void onReload(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) {
            event.getPlayerList().getPlayers().forEach(Bestiary::tell);
        }
    }

    /** Sends all that the player knows. To be called when something of it changes, like the number of their hunts. */
    public static void tell(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new BestiaryChanged(player.getData(KNOWN).stream().map(species -> page(player, species)).toList()));
    }

    private static BeastPage page(ServerPlayer player, ResourceLocation species) {
        return new BeastPage(species, HuntBook.of(player.server).hunter(player.getUUID()).tally(species.toString()),
                BuiltInRegistries.ENTITY_TYPE.getOptional(species).map(type -> Materials.of(player, type)).orElse(List.of()));
    }
}

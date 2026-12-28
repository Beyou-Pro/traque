package dev.wyverncraft.forge;

import com.mojang.serialization.Codec;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.client.forge.ClientWishes;
import dev.wyverncraft.client.forge.ForgeScreen;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/** Everything the game has to know about the forge, except its look. */
public final class Forge {
    private static final String PROTOCOL = "1";
    private static final String NAME = "forge";

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Wyverncraft.ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Wyverncraft.ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Wyverncraft.ID);
    private static final DeferredRegister<RecipeType<?>> TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, Wyverncraft.ID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, Wyverncraft.ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Wyverncraft.ID);

    public static final DeferredBlock<ForgeBlock> BLOCK = BLOCKS.registerBlock(NAME, ForgeBlock::new, BlockBehaviour.Properties.of()
            .mapColor(MapColor.STONE).requiresCorrectToolForDrops().strength(3.5f).sound(SoundType.STONE).lightLevel(state -> 9).noOcclusion());
    public static final DeferredItem<?> ITEM = ITEMS.registerSimpleBlockItem(BLOCK);
    public static final Supplier<MenuType<ForgeMenu>> MENU = MENUS.register(NAME, () -> new MenuType<>(ForgeMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final Supplier<RecipeType<ForgeRecipe>> RECIPES = TYPES.register(NAME, () -> RecipeType.simple(Wyverncraft.id(NAME)));

    /** See {@link Wishlist}. Kept through death. The name is that of the saves of 0.20.0, so that what was followed there is a wish now. */
    public static final Supplier<AttachmentType<List<ResourceLocation>>> WISHES = ATTACHMENTS.register("pinned_recipe", Wishlist::type);

    /**
     * What one item is worth to reinforce a piece, in {@code data/wyverncraft/data_maps/item/forge_points.json}, also in the jar of another mod: the
     * game puts all of them together.
     */
    private static final DataMapType<Item, Integer> POINTS = DataMapType.builder(Wyverncraft.id("forge_points"), Registries.ITEM, Codec.intRange(1, 10000))
            .synced(Codec.intRange(1, 10000), true).build();

    private Forge() {}

    public static void register(IEventBus modBus) {
        SERIALIZERS.register(NAME, () -> ForgeRecipe.SERIALIZER);
        for (var register : new DeferredRegister<?>[] {BLOCKS, ITEMS, MENUS, TYPES, SERIALIZERS, ATTACHMENTS}) {
            register.register(modBus);
        }
        modBus.addListener((RegisterDataMapTypesEvent event) -> event.register(POINTS));
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
                event.accept(ITEM);
            }
        });
        modBus.addListener(Forge::registerPackets);
    }

    /** The client lambda bodies only run on clients, so a dedicated server never loads the client class. */
    private static void registerPackets(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(PROTOCOL);
        registrar.playToServer(ForgeRequest.TYPE, ForgeRequest.CODEC, (message, context) -> ForgeMenu.answer((ServerPlayer) context.player(), message));
        registrar.playToServer(JewelRequest.TYPE, JewelRequest.CODEC, (message, context) -> ForgeMenu.answer((ServerPlayer) context.player(), message));
        registrar.playToServer(WishRequest.TYPE, WishRequest.CODEC, (message, context) -> Wishlist.answer((ServerPlayer) context.player(), message));
        registrar.playToClient(WishlistChanged.TYPE, WishlistChanged.CODEC, (message, context) -> ClientWishes.follow(message));
        registrar.playToClient(ForgeAnswer.TYPE, ForgeAnswer.CODEC, (message, context) -> ForgeScreen.onAnswer(message));
        registrar.playToClient(ForgeStatus.TYPE, ForgeStatus.CODEC, (message, context) -> ForgeScreen.onStatus(message));
    }

    /** Points of one item of this kind, 0 when it reinforces nothing. */
    public static int points(Item item) {
        Integer points = BuiltInRegistries.ITEM.wrapAsHolder(item).getData(POINTS);
        return points == null ? 0 : points;
    }

    /** Every item that reinforces something, from the least to the most. */
    public static List<Item> materials() {
        return BuiltInRegistries.ITEM.getDataMap(POINTS).entrySet().stream().sorted(Map.Entry.comparingByValue())
                .map(entry -> BuiltInRegistries.ITEM.get(entry.getKey())).filter(Objects::nonNull).toList();
    }

    @Nullable
    static ForgeRecipe recipe(RecipeManager recipes, ResourceLocation id) {
        return recipes.byKey(id).map(recipe -> recipe.value() instanceof ForgeRecipe ours ? ours : null).orElse(null);
    }

    static boolean isUnlocked(ServerPlayer player, ForgeRecipe recipe) {
        return recipe.requires().isEmpty() || advancement(player, recipe).filter(needed -> player.getAdvancements().getOrStartProgress(needed).isDone()).isPresent();
    }

    /** Name of what the recipe requires. */
    static Component lock(ServerPlayer player, ForgeRecipe recipe) {
        return advancement(player, recipe).flatMap(needed -> needed.value().display()).map(DisplayInfo::getTitle)
                .orElseGet(() -> Component.literal(recipe.requires().orElseThrow().toString()));
    }

    private static Optional<AdvancementHolder> advancement(ServerPlayer player, ForgeRecipe recipe) {
        return Optional.ofNullable(player.server.getAdvancements().get(recipe.requires().orElseThrow()));
    }
}

package dev.wyverncraft.hub.social;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.client.hub.social.ClientWrestling;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** What hunters do together between two hunts: a barrel for arm wrestling, stools and benches. */
public final class Social {
    private static final String PROTOCOL = "1";
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Wyverncraft.ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Wyverncraft.ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Wyverncraft.ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Wyverncraft.ID);

    public static final DeferredBlock<BarrelBlock> BARREL = BLOCKS.registerBlock("arm_wrestling_barrel", BarrelBlock::new, wooden());
    public static final DeferredBlock<StoolBlock> STOOL = BLOCKS.registerBlock("stool", StoolBlock::new, wooden());
    public static final DeferredBlock<BenchBlock> BENCH = BLOCKS.registerBlock("bench", BenchBlock::new, wooden());
    private static final List<DeferredItem<?>> BLOCK_ITEMS =
            List.of(ITEMS.registerSimpleBlockItem(BARREL), ITEMS.registerSimpleBlockItem(STOOL), ITEMS.registerSimpleBlockItem(BENCH));

    public static final Supplier<EntityType<Seat>> SEAT = ENTITIES.register("seat", () -> EntityType.Builder.<Seat>of(Seat::new, MobCategory.MISC)
            .sized(0.25f, 0.25f).passengerAttachments(0f).noSave().noSummon().fireImmune().clientTrackingRange(10).build("seat"));

    /** A hunter in the middle of a match. Both sides; there is none otherwise. */
    public record Held(BlockPos barrel, Direction facing) {}

    private static final Supplier<AttachmentType<Held>> HELD =
            ATTACHMENTS.register("arm_wrestling", () -> AttachmentType.builder(() -> new Held(BlockPos.ZERO, Direction.NORTH)).build());
    /** Wins in a row against the computer. */
    static final Supplier<AttachmentType<Integer>> STREAK = ATTACHMENTS.register("arm_wrestling_streak", () -> AttachmentType.builder(() -> 0).build());
    /** Of a level, by the place of the barrel. */
    static final Supplier<AttachmentType<Map<BlockPos, Match>>> MATCHES =
            ATTACHMENTS.register("arm_wrestling_matches", () -> AttachmentType.<Map<BlockPos, Match>>builder(() -> new HashMap<>()).build());

    private Social() {}

    /** Null outside a match. */
    @Nullable
    public static Held held(Player player) {
        return player.getExistingData(HELD).orElse(null);
    }

    /** Both sides: the server decides, the clients repeat it. Null to let go. */
    public static void hold(Player player, @Nullable Held held) {
        if (held == null) {
            player.removeData(HELD);
        } else {
            player.setData(HELD, held);
        }
    }

    private static BlockBehaviour.Properties wooden() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS).strength(2).sound(SoundType.WOOD).ignitedByLava()
                .noOcclusion();
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        ATTACHMENTS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
                BLOCK_ITEMS.forEach(event::accept);
            }
        });
        // The client lambda body only runs on clients.
        modBus.addListener((RegisterPayloadHandlersEvent event) -> event.registrar(PROTOCOL)
                .playToServer(PullRequest.TYPE, PullRequest.CODEC, (message, context) -> ArmWrestling.pull((ServerPlayer) context.player()))
                .playToClient(BoutShown.TYPE, BoutShown.CODEC, (message, context) -> ClientWrestling.onShown(message)));
    }
}

package dev.wyverncraft.hunt;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.client.hunt.HuntScreen;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The hunting board: a block that opens the hunting book on its contracts. */
public final class Board {
    private static final String PROTOCOL = "1", NAME = "hunting_board";
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Wyverncraft.ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Wyverncraft.ID);

    public static final DeferredBlock<BoardBlock> BLOCK = BLOCKS.registerBlock(NAME, BoardBlock::new, BlockBehaviour.Properties.of()
            .mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS).strength(2).sound(SoundType.WOOD).ignitedByLava().noOcclusion());
    public static final DeferredItem<?> ITEM = ITEMS.registerSimpleBlockItem(BLOCK);

    /** Server to one client: show the contracts. */
    public record Opened() implements CustomPacketPayload {
        public static final Type<Opened> TYPE = new Type<>(Wyverncraft.id("board_opened"));
        private static final StreamCodec<ByteBuf, Opened> CODEC = StreamCodec.unit(new Opened());

        @Override
        public Type<Opened> type() {
            return TYPE;
        }
    }

    private Board() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(Contract::register);
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
                event.accept(ITEM);
            }
        });
        // The client lambda body only runs on clients.
        modBus.addListener((RegisterPayloadHandlersEvent event) -> event.registrar(PROTOCOL)
                .playToClient(Opened.TYPE, Opened.CODEC, (message, context) -> HuntScreen.openContracts()));
    }
}

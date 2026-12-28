package dev.wyverncraft.beast.baton;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.beast.GreatBeast;
import dev.wyverncraft.client.beast.BatonScreen;
import dev.wyverncraft.client.beast.BeastOverlay;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** For those who run the server: a right click on a great beast, even far away, opens a menu that makes it do any of its moves, breaks it and
 * changes its state. It also shows how the beasts work, see {@link BeastWatch}. */
public final class BeastBaton extends Item {
    private static final String PROTOCOL = "2";
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Wyverncraft.ID);
    public static final DeferredItem<Item> ITEM = ITEMS.registerItem("beast_baton", BeastBaton::new, new Properties().stacksTo(1).rarity(Rarity.EPIC));

    /** In blocks. One that flies can be reached, and orders still come to it a little further. */
    private static final double REACH = 64, OBEYS_WITHIN = 128;

    private BeastBaton(Properties properties) {
        super(properties);
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
                event.accept(ITEM);
            }
        });
        // The client lambda body only runs on clients.
        modBus.addListener((RegisterPayloadHandlersEvent event) -> event.registrar(PROTOCOL)
                .playToServer(BatonOrder.TYPE, BatonOrder.CODEC, (message, context) -> answer((ServerPlayer) context.player(), message))
                .playToClient(BatonOpened.TYPE, BatonOpened.CODEC, (message, context) -> BatonScreen.open(message))
                .playToServer(BatonChange.TYPE, BatonChange.CODEC, (message, context) -> change((ServerPlayer) context.player(), message))
                .playToServer(Watched.TYPE, Watched.CODEC, (message, context) -> BeastWatch.watch((ServerPlayer) context.player(), message))
                .playToClient(BeastReport.TYPE, BeastReport.CODEC, (message, context) -> BeastOverlay.show(message))
                .playToClient(SliceShown.TYPE, SliceShown.CODEC, (message, context) -> BeastOverlay.show(message))
                .playToClient(RayShown.TYPE, RayShown.CODEC, (message, context) -> BeastOverlay.show(message)));
    }

    static boolean mayDirect(Player player) {
        return player.hasPermissions(Commands.LEVEL_GAMEMASTERS);
    }

    /** A click on a creature comes here too, when neither of them does anything with it. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer admin) {
            GreatBeast<?, ?> beast = mayDirect(admin) ? aimedAt(admin) : null;
            if (beast != null) {
                PacketDistributor.sendToPlayer(admin, new BatonOpened(beast.getId(), beast.isHeld(), beast.repeats(), BeastWatch.of(admin)));
            } else {
                admin.displayClientMessage(Component.translatable("message.wyverncraft." + (mayDirect(admin) ? "baton_nobody" : "operators_only")), true);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /** The living beast in the middle of the view, or null. */
    @Nullable
    public static GreatBeast<?, ?> aimedAt(Player player) {
        Vec3 eye = player.getEyePosition(), way = player.getLookAngle().scale(REACH);
        Vec3 end = player.level().clip(new ClipContext(eye, eye.add(way), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player)).getLocation();
        var hit = ProjectileUtil.getEntityHitResult(player.level(), player, eye, end, new AABB(eye, end).inflate(1), entity -> beast(entity) != null);
        return hit == null ? null : beast(hit.getEntity());
    }

    @Nullable
    private static GreatBeast<?, ?> beast(@Nullable Entity entity) {
        return (entity instanceof PartEntity<?> part ? part.getParent() : entity) instanceof GreatBeast<?, ?> beast && beast.isAlive() ? beast : null;
    }

    public static void answer(ServerPlayer player, BatonOrder order) {
        var beast = directed(player, order.beast());
        if (beast != null) {
            beast.direct(order.held(), order.repeats(), order.move());
        }
    }

    public static void change(ServerPlayer player, BatonChange change) {
        var beast = directed(player, change.beast());
        if (beast == null || change.chosen() < 0) {
            return;
        }
        if (change.part()) {
            if (change.chosen() < beast.species().parts().size()) {
                beast.breakNow(beast.species().parts().get(change.chosen()));
            }
        } else if (change.chosen() < beast.conditions().size()) {
            beast.conditions().get(change.chosen()).put().run();
        }
    }

    /** The beast that this player may change now, or null. */
    @Nullable
    private static GreatBeast<?, ?> directed(ServerPlayer player, int id) {
        var beast = beast(player.level().getEntity(id));
        return beast != null && mayDirect(player) && player.isHolding(ITEM.get()) && player.distanceTo(beast) <= OBEYS_WITHIN ? beast : null;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.wyverncraft.beast_baton.help").withStyle(ChatFormatting.GRAY));
    }
}

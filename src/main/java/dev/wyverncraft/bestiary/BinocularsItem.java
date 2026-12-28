package dev.wyverncraft.bestiary;

import dev.wyverncraft.beast.GreatBeast;
import dev.wyverncraft.beast.Sight;
import dev.wyverncraft.bestiary.rules.Observation;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpyglassItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Watching a great beast through them for long enough puts its species in the {@link Bestiary}. The rest is the spyglass of the game. */
public final class BinocularsItem extends SpyglassItem {
    /** In blocks. */
    private static final double REACH = 96;

    BinocularsItem(Properties properties) {
        super(properties);
    }

    public static boolean isLookingThrough(Player player) {
        return player.isUsingItem() && player.getUseItem().getItem() instanceof BinocularsItem;
    }

    /** What this player has kept in view until now, or null. */
    @Nullable
    public static Observation observation(Player player) {
        Observation observation = player.getData(Bestiary.OBSERVATION);
        return observation.isGoingOn(player.tickCount) ? observation : null;
    }

    /** On both sides: the client counts too, to show it. */
    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int left) {
        if (!(user instanceof Player player)) {
            return;
        }
        GreatBeast<?, ?> beast = Sight.beast(player, REACH);
        if (beast == null) {
            return;
        }
        Observation observation = player.getData(Bestiary.OBSERVATION).see(beast.getId(), player.tickCount);
        player.setData(Bestiary.OBSERVATION, observation);
        if (player instanceof ServerPlayer watcher && observation.isJustEnough()) {
            Bestiary.discover(watcher, beast.getType());
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.wyverncraft.binoculars.help").withStyle(ChatFormatting.GRAY));
    }
}

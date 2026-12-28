package dev.wyverncraft.beast.carving;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import java.util.ArrayList;
import java.util.List;

/** What the beasts give, straight into the inventory of a hunter. */
public final class Rewards {
    private Rewards() {}

    /** The loot table {@code data/<namespace>/loot_table/beast/<path>.json}. */
    public static ResourceKey<LootTable> table(ResourceLocation name) {
        return ResourceKey.create(Registries.LOOT_TABLE, name.withPrefix("beast/"));
    }

    /**
     * Rolls this table for this player alone. What does not fit in the inventory falls at their feet.
     *
     * @param why shown before what was given
     */
    public static void give(ServerPlayer player, Entity from, ResourceKey<LootTable> table, Component why) {
        player.displayClientMessage(giveQuietly(player, from, table, why), true);
    }

    /** @return the line to show */
    public static Component giveQuietly(ServerPlayer player, Entity from, ResourceKey<LootTable> table, Component why) {
        var params = new LootParams.Builder(player.serverLevel()).withParameter(LootContextParams.THIS_ENTITY, player)
                .withParameter(LootContextParams.ORIGIN, from.position()).withLuck(player.getLuck()).create(LootContextParamSets.GIFT);
        List<Component> given = new ArrayList<>();
        for (ItemStack stack : player.server.reloadableRegistries().getLootTable(table).getRandomItems(params)) {
            given.add(Component.translatable("message.wyverncraft.stack", stack.getCount(), stack.getHoverName()));
            if (!player.getInventory().add(stack) || !stack.isEmpty()) {
                player.drop(stack, false);
            }
        }
        if (given.isEmpty()) {
            return why;
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.4f, 1.5f);
        return Component.translatable("message.wyverncraft.reward", why, ComponentUtils.formatList(given, Component.literal(", ")));
    }
}

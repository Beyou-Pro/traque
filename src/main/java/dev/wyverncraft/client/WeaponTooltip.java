package dev.wyverncraft.client;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.damage.Weapons;
import dev.wyverncraft.dummy.HitSeries;
import dev.wyverncraft.equipment.Equipment;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.Locale;

/** What a weapon is worth, right under its name. */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
final class WeaponTooltip {
    private WeaponTooltip() {}

    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        if (!Weapons.isGreatsword(event.getItemStack())) {
            return;
        }
        var stats = Weapons.stats(event.getItemStack());
        var lines = event.getToolTip();
        int at = Math.min(1, lines.size());
        lines.add(at++, Component.translatable("tooltip.wyverncraft.raw", HitSeries.format(stats.raw()), Names.text(stats.type()))
                .withStyle(ChatFormatting.GRAY));
        if (stats.element().isPresent()) {
            var charge = stats.element().get();
            lines.add(at++, Component.translatable("tooltip.wyverncraft.element", Names.text(charge.type()), HitSeries.format(charge.value()))
                    .withColor(ElementColors.of(charge.type())));
        }
        if (stats.affinity() != 0) {
            lines.add(at++, Component.translatable("tooltip.wyverncraft.affinity", (stats.affinity() > 0 ? "+" : "") + HitSeries.format(stats.affinity()))
                    .withStyle(stats.affinity() > 0 ? ChatFormatting.GREEN : ChatFormatting.RED));
        }
        var sharpness = Weapons.sharpness(event.getItemStack());
        lines.add(at++, Component.translatable("tooltip.wyverncraft.sharpness", Names.text(sharpness), String.format(Locale.ROOT, "%.2f", sharpness.physical()))
                .withColor(SharpnessColors.of(sharpness)));
        if (event.getEntity() == null || Equipment.weapon(event.getEntity()) != event.getItemStack()) {
            lines.add(at, Component.translatable("tooltip.wyverncraft.equip").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}

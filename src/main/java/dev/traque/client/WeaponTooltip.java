package dev.traque.client;

import dev.traque.Traque;
import dev.traque.damage.Names;
import dev.traque.damage.Weapons;
import dev.traque.dummy.HitSeries;
import dev.traque.equipment.Equipment;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.Locale;

/** What a weapon is worth, right under its name. */
@EventBusSubscriber(modid = Traque.ID, value = Dist.CLIENT)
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
        lines.add(at++, Component.translatable("tooltip.traque.raw", HitSeries.format(stats.raw()), Names.text(stats.type()))
                .withStyle(ChatFormatting.GRAY));
        if (stats.element().isPresent()) {
            var charge = stats.element().get();
            lines.add(at++, Component.translatable("tooltip.traque.element", Names.text(charge.type()), HitSeries.format(charge.value()))
                    .withColor(ElementColors.of(charge.type())));
        }
        if (stats.affinity() != 0) {
            lines.add(at++, Component.translatable("tooltip.traque.affinity", (stats.affinity() > 0 ? "+" : "") + HitSeries.format(stats.affinity()))
                    .withStyle(stats.affinity() > 0 ? ChatFormatting.GREEN : ChatFormatting.RED));
        }
        var sharpness = Weapons.sharpness(event.getItemStack());
        lines.add(at++, Component.translatable("tooltip.traque.sharpness", Names.text(sharpness), String.format(Locale.ROOT, "%.2f", sharpness.physical()))
                .withColor(SharpnessColors.of(sharpness)));
        if (event.getEntity() == null || Equipment.weapon(event.getEntity()) != event.getItemStack()) {
            lines.add(at, Component.translatable("tooltip.traque.equip").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}

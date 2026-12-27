package dev.wyverncraft.client;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.rules.ArmourPiece;
import dev.wyverncraft.armour.rules.Protection;
import dev.wyverncraft.armour.rules.Worn;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.equipment.Place;
import net.minecraft.ChatFormatting;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** What a piece of armour is worth, right under its name, and what the player gets from all that is worn. */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
final class ArmourTooltip {
    private static final int SKILL = 0xF2C14E;

    private ArmourTooltip() {}

    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        Player player = event.getEntity();
        ArmourPiece piece = player == null ? null : Armour.piece(stack, player.getEquipmentSlotForItem(stack));
        if (piece == null) {
            return;
        }
        Place place = Place.of(stack);
        boolean equipped = place != null && Equipment.of(player).get(place) == stack;
        List<Component> lines = lines(piece, Armour.worn(player), player.registryAccess());
        if (place != null && !equipped) {
            lines.add(Component.translatable("tooltip.wyverncraft.equip").withStyle(ChatFormatting.DARK_GRAY));
        }
        event.getToolTip().addAll(Math.min(1, event.getToolTip().size()), lines);
    }

    static List<Component> lines(ArmourPiece piece, Worn worn, RegistryAccess registries) {
        List<Component> lines = new ArrayList<>();
        if (piece.defence() > 0) {
            lines.add(Component.translatable("tooltip.wyverncraft.defence", piece.defence()).withStyle(ChatFormatting.GRAY));
        }
        for (Element element : piece.resistances().keySet()) {
            int value = piece.resistances().get(element);
            if (value != 0) {
                lines.add(Component.translatable("tooltip.wyverncraft.resistance", Names.text(element), signed(value))
                        .withStyle(value > 0 ? ChatFormatting.GRAY : ChatFormatting.RED));
            }
        }
        for (var skill : piece.skills().entrySet()) {
            int most = Armour.maxLevel(registries, skill.getKey());
            // A skill that no data pack defines does nothing.
            if (most > 0) {
                lines.add(Component.translatable("tooltip.wyverncraft.skill", Armour.skillName(skill.getKey()), skill.getValue(),
                        worn.level(skill.getKey()), most).withColor(SKILL));
            }
        }
        piece.set().ifPresent(id -> {
            lines.add(Component.translatable("tooltip.wyverncraft.set", Armour.setName(id), worn.pieces(id)).withStyle(ChatFormatting.GRAY));
            Armour.set(registries, id).ifPresent(set -> set.bonuses().forEach(bonus ->
                    lines.add(Component.translatable("tooltip.wyverncraft.set_bonus", bonus.pieces(), levels(bonus.skills()))
                            .withStyle(worn.pieces(id) >= bonus.pieces() ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY))));
        });
        if (worn.defence() > 0) {
            lines.add(Component.translatable("tooltip.wyverncraft.worn", worn.defence(),
                    Math.round(100 * (1 - Protection.defence(worn.defence())))).withStyle(ChatFormatting.DARK_GREEN));
        }
        return lines;
    }

    private static MutableComponent levels(Map<String, Integer> skills) {
        MutableComponent all = Component.empty();
        skills.forEach((skill, level) -> all.append(all.getSiblings().isEmpty() ? "" : ", ").append(Armour.skillName(skill)).append(" +" + level));
        return all;
    }

    private static String signed(int value) {
        return value > 0 ? "+" + value : String.valueOf(value);
    }
}

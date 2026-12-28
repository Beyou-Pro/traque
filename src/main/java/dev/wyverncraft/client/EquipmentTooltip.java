package dev.wyverncraft.client;

import dev.wyverncraft.api.WeaponFamilies;
import dev.wyverncraft.damage.SharpnessColors;
import dev.wyverncraft.damage.ElementColors;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.Skills;
import dev.wyverncraft.armour.rules.ArmourGroup;
import dev.wyverncraft.armour.rules.ArmourPiece;
import dev.wyverncraft.armour.rules.ArmourSet;
import dev.wyverncraft.armour.rules.Carrier;
import dev.wyverncraft.armour.rules.Jewel;
import dev.wyverncraft.armour.rules.Protection;
import dev.wyverncraft.armour.rules.Skill;
import dev.wyverncraft.armour.rules.SkillFamily;
import dev.wyverncraft.armour.rules.Socket;
import dev.wyverncraft.armour.rules.Worn;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.damage.Weapons;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.dummy.HitSeries;
import dev.wyverncraft.equipment.Equipment;
import dev.wyverncraft.equipment.Place;
import dev.wyverncraft.equipment.Rarity;
import net.minecraft.ChatFormatting;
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
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

/** What a weapon, a piece of armour, a talisman or a jewel is worth, right under its name. */
@EventBusSubscriber(modid = Wyverncraft.ID, value = Dist.CLIENT)
public final class EquipmentTooltip {
    private static final int SKILL = 0xF2C14E, SOCKET = 0x8FB8C9;

    private EquipmentTooltip() {}

    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        Player player = event.getEntity();
        List<Component> lines = facts(stack, player);
        if (player != null) {
            Worn worn = Armour.worn(player);
            if (Armour.piece(stack, player.getEquipmentSlotForItem(stack)) != null && worn.defence() > 0) {
                float defence = worn.defence(Skills.now(player));
                lines.add(Component.translatable("tooltip.wyverncraft.worn", Math.round(defence),
                        Math.round(100 * (1 - Protection.defence(defence)))).withStyle(ChatFormatting.DARK_GREEN));
            }
            Place place = Place.of(stack);
            if (place != null && Equipment.of(player).get(place) != stack) {
                lines.add(Component.translatable("tooltip.wyverncraft.equip").withStyle(ChatFormatting.DARK_GRAY));
            }
        }
        event.getToolTip().addAll(Math.min(1, event.getToolTip().size()), lines);
    }

    /**
     * Only what the item itself says. Empty for an item that is not equipment.
     *
     * @param player to tell what is already worn, null outside a world
     */
    public static List<Component> facts(ItemStack stack, Player player) {
        List<Component> lines = new ArrayList<>();
        int rarity = Rarity.of(stack);
        if (rarity > 0) {
            lines.add(Component.translatable("tooltip.wyverncraft.rarity", Rarity.label(rarity)).withStyle(ChatFormatting.GRAY));
        }
        if (WeaponFamilies.isWeapon(stack)) {
            weapon(lines, stack);
        }
        ArmourPiece piece = player == null ? null : Armour.piece(stack, player.getEquipmentSlotForItem(stack));
        if (piece != null) {
            piece(lines, stack, piece, Armour.worn(player), Armour.catalogue(player.registryAccess()));
        }
        Jewel jewel = stack.get(Armour.JEWEL.get());
        if (jewel != null && player != null) {
            lines.add(Component.translatable("tooltip.wyverncraft.jewel", socket(jewel.kind(), jewel.tier())).withColor(SOCKET));
            var known = Armour.catalogue(player.registryAccess());
            skills(lines, jewel.skills(), Armour.worn(player), known, jewel.kind()::equals);
            effects(lines, jewel.skills(), known);
        }
        return lines;
    }

    private static void weapon(List<Component> lines, ItemStack stack) {
        var stats = Weapons.stats(stack);
        lines.add(Component.translatable("tooltip.wyverncraft.raw", HitSeries.format(stats.raw()), Names.text(stats.type())).withStyle(ChatFormatting.GRAY));
        stats.element().ifPresent(charge -> lines.add(Component.translatable("tooltip.wyverncraft.element", Names.text(charge.type()),
                HitSeries.format(charge.value())).withColor(ElementColors.of(charge.type()))));
        if (stats.affinity() != 0) {
            lines.add(Component.translatable("tooltip.wyverncraft.affinity", (stats.affinity() > 0 ? "+" : "") + HitSeries.format(stats.affinity()))
                    .withStyle(stats.affinity() > 0 ? ChatFormatting.GREEN : ChatFormatting.RED));
        }
        var sharpness = ShownEdge.of(stack).level();
        lines.add(Component.translatable(SharpnessTooltip.LINE, Names.text(sharpness), String.format(Locale.ROOT, "%.2f", sharpness.physical()))
                .withColor(SharpnessColors.of(sharpness)));
    }

    private static void piece(List<Component> lines, ItemStack stack, ArmourPiece piece, Worn worn, Worn.Catalogue known) {
        Carrier carrier = Armour.carrier(stack);
        if (carrier != Carrier.WEAPON) {
            if (piece.defence() > 0) {
                lines.add(Component.translatable("tooltip.wyverncraft.defence", piece.defence()).withStyle(ChatFormatting.GRAY));
            }
            piece.resistances().forEach((element, value) -> {
                if (value != 0) {
                    lines.add(resistance(element, value));
                }
            });
        }
        var reinforcement = stack.get(Armour.REINFORCEMENT.get());
        if (reinforcement != null) {
            var state = Armour.reinforced(stack);
            var line = Component.translatable("tooltip.wyverncraft.reinforced", state.level(), reinforcement.highest());
            lines.add((state.credit() > 0 ? line.append(Component.translatable("tooltip.wyverncraft.credit", state.credit())) : line)
                    .withStyle(ChatFormatting.GRAY));
        }
        skills(lines, piece.skills(), worn, known, carrier::admits);
        if (carrier == Carrier.TALISMAN) {
            effects(lines, piece.skills(), known);
        }
        var jewels = Armour.jewels(stack);
        for (int i = 0; i < piece.sockets().size(); i++) {
            Socket socket = piece.sockets().get(i);
            Component content = jewels.get(i).isEmpty() ? Component.translatable("tooltip.wyverncraft.socket_empty") : jewels.get(i).getHoverName();
            lines.add(Component.translatable("tooltip.wyverncraft.socket", socket(socket.kind(), socket.tier()), content).withColor(SOCKET));
            Jewel jewel = jewels.get(i).get(Armour.JEWEL.get());
            if (jewel != null) {
                skills(lines, jewel.skills(), worn, known, family -> carrier.admits(family) && family == jewel.kind() && socket.accepts(jewel));
            }
        }
        if (carrier == Carrier.ARMOUR) {
            piece.set().ifPresent(id -> set(lines, id, known.set(id), worn));
            piece.groups().forEach(id -> group(lines, id, known.group(id), worn));
        }
    }

    private static Component resistance(Element element, int value) {
        return Component.translatable("tooltip.wyverncraft.resistance", Names.text(element), value > 0 ? "+" + value : String.valueOf(value))
                .withStyle(value > 0 ? ChatFormatting.GRAY : ChatFormatting.RED);
    }

    /** "Weapon I". */
    public static MutableComponent socket(SkillFamily kind, int tier) {
        return Component.translatable("socket.wyverncraft." + Names.of(kind), Component.translatable("enchantment.level." + tier));
    }

    /** @param works the families that do something from there */
    private static void skills(List<Component> lines, Map<String, Integer> skills, Worn worn, Worn.Catalogue known, Predicate<SkillFamily> works) {
        skills.forEach((id, level) -> {
            Skill skill = known.skill(id);
            if (skill == null) {
                lines.add(Component.translatable("tooltip.wyverncraft.skill_unknown", id).withStyle(ChatFormatting.DARK_GRAY));
            } else if (!works.test(skill.family())) {
                lines.add(Component.translatable("tooltip.wyverncraft.skill_useless", Armour.skillName(id), level,
                        Component.translatable("skill_family.wyverncraft." + Names.of(skill.family()))).withStyle(ChatFormatting.DARK_GRAY));
            } else {
                lines.add(Component.translatable("tooltip.wyverncraft.skill", Armour.skillName(id), level, worn.level(id), skill.maxLevel())
                        .withColor(SKILL));
            }
        });
    }

    /** What the levels of this item do by themselves. */
    private static void effects(List<Component> lines, Map<String, Integer> skills, Worn.Catalogue known) {
        skills.forEach((id, level) -> {
            Skill skill = known.skill(id);
            if (skill != null) {
                SkillText.lines(skill.level(Math.min(level, skill.maxLevel()))).values()
                        .forEach(line -> lines.add(line.copy().withStyle(ChatFormatting.GRAY)));
            }
        });
    }

    /** What the sets and the groups that are worn count for. */
    static List<Component> sets(Worn worn, Worn.Catalogue known) {
        List<Component> lines = new ArrayList<>();
        worn.sets().keySet().forEach(id -> set(lines, id, known.set(id), worn));
        worn.groups().keySet().forEach(id -> group(lines, id, known.group(id), worn));
        return lines;
    }

    private static void group(List<Component> lines, String id, ArmourGroup group, Worn worn) {
        int count = worn.groups().getOrDefault(id, 0);
        lines.add(Component.translatable("tooltip.wyverncraft.set", Armour.groupName(id), count).withStyle(ChatFormatting.GRAY));
        if (group != null) {
            lines.add(bonus(group.pieces(), group.skills(), count >= group.pieces()));
        }
    }

    private static void set(List<Component> lines, String id, ArmourSet set, Worn worn) {
        int count = worn.pieces(id);
        lines.add(Component.translatable("tooltip.wyverncraft.set", Armour.setName(id), count).withStyle(ChatFormatting.GRAY));
        if (set != null) {
            var active = set.active(count);
            set.tiers().forEach(tier -> lines.add(bonus(tier.pieces(), tier.skills(), active.contains(tier))));
        }
    }

    private static Component bonus(int pieces, Map<String, Integer> skills, boolean active) {
        MutableComponent levels = Component.empty();
        skills.forEach((id, level) -> levels.append(levels.getSiblings().isEmpty() ? "" : ", ").append(Armour.skillName(id)).append(" +" + level));
        return Component.translatable("tooltip.wyverncraft.set_bonus", pieces, levels).withStyle(active ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY);
    }
}

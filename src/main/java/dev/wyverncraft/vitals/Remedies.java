package dev.wyverncraft.vitals;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.rules.SkillParameter;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

import java.util.Set;

/** What the skills change to care, food, drinks and effects, whatever item or mod they come from. */
@EventBusSubscriber(modid = Wyverncraft.ID)
public final class Remedies {
    private Remedies() {}

    private static boolean isEaten(ItemStack stack) {
        return stack.getUseAnimation() == UseAnim.EAT || stack.getUseAnimation() == UseAnim.DRINK;
    }

    /** Time to use this item, asked by both sides for every player they see. */
    public static int useTicks(ItemStack stack, LivingEntity user, int ticks) {
        return user instanceof Player player && isEaten(stack)
                ? Math.max(1, Mth.ceil(ticks * Armour.worn(player).value(SkillParameter.EATING_TIME))) : ticks;
    }

    /** The effect as this creature will feel it. */
    public static MobEffectInstance felt(LivingEntity creature, MobEffectInstance effect) {
        if (!(creature instanceof ServerPlayer player) || effect.isInfiniteDuration()) {
            return effect;
        }
        float factor = 1;
        if (effect.is(MobEffects.POISON)) {
            factor = Armour.worn(player).value(SkillParameter.POISON_TIME);
        } else if (effect.getEffect().value().isBeneficial() && isFinishing(player)) {
            factor = Armour.worn(player).value(SkillParameter.EFFECT_TIME);
        }
        // Too short to be felt is what an immune hunter gets, but then onEffect refuses it first.
        return factor == 1 ? effect : new MobEffectInstance(effect.getEffect(), Math.max(1, Math.round(effect.getDuration() * factor)),
                effect.getAmplifier(), effect.isAmbient(), effect.isVisible(), effect.showIcon());
    }

    /** Whether what gives an effect now is what the player has just eaten or drunk. */
    private static boolean isFinishing(ServerPlayer player) {
        return player.isUsingItem() && player.getUseItemRemainingTicks() <= 0 && isEaten(player.getUseItem());
    }

    @SubscribeEvent
    static void onEffect(MobEffectEvent.Applicable event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getEffectInstance().is(MobEffects.POISON)
                && Armour.worn(player).value(SkillParameter.POISON_TIME) == 0) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    /** Red health comes back without this. */
    @SubscribeEvent
    static void onHeal(LivingHealEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            event.setAmount(event.getAmount() * Armour.worn(player).value(SkillParameter.HEALING));
        }
    }

    @SubscribeEvent
    static void onEaten(LivingEntityUseItemEvent.Finish event) {
        ItemStack before = event.getItem();
        if (event.getEntity() instanceof ServerPlayer player && isEaten(before) && !player.hasInfiniteMaterials()
                && Armour.worn(player).happens(SkillParameter.LEFTOVERS, Set.of(), player.getRandom().nextFloat())
                && takeBackContainer(player, before)) {
            event.setResultStack(before.copy());
            // The client has already counted one less.
            player.containerMenu.sendAllDataToRemote();
        }
    }

    /** The empty bottle or bowl that eating one of several gave. False when it is nowhere in the inventory: then nothing is kept. */
    private static boolean takeBackContainer(ServerPlayer player, ItemStack eaten) {
        FoodProperties food = eaten.get(DataComponents.FOOD);
        ItemStack container = eaten.hasCraftingRemainingItem() ? eaten.getCraftingRemainingItem()
                : food != null ? food.usingConvertsTo().orElse(ItemStack.EMPTY) : ItemStack.EMPTY;
        return eaten.getCount() == 1 || container.isEmpty()
                || player.getInventory().clearOrCountMatchingItems(stack -> ItemStack.isSameItemSameComponents(stack, container), 1,
                player.inventoryMenu.getCraftSlots()) == 1;
    }
}

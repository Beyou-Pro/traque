package dev.wyverncraft.vitals;

import dev.wyverncraft.api.AddonApi;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.rules.CombatRules;
import dev.wyverncraft.combat.rules.Stamina;
import dev.wyverncraft.vitals.rules.Vitals;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** What hunters eat and drink with the weapon away. It works once the whole of it is gone, and gives its container back. */
@AddonApi
public final class SupplyItem extends Item {
    private static final int USE_TICKS = 32, TICKS_PER_MINUTE = 1200;

    private final UseAnim animation;
    private final Predicate<Player> useful;
    private final Consumer<ServerPlayer> effect;
    private final Component description;

    /**
     * For something else than a ration, a potion or a meal.
     *
     * @param useful      whether it would do anything now. Both sides ask.
     * @param effect      once it is finished, on the server
     * @param description what it does, under its name
     */
    public SupplyItem(Properties properties, UseAnim animation, Predicate<Player> useful, Consumer<ServerPlayer> effect, Component description) {
        super(properties);
        this.animation = animation;
        this.useful = useful;
        this.effect = effect;
        this.description = description.copy().withStyle(ChatFormatting.GRAY);
    }

    public static SupplyItem ration(Properties properties) {
        return new SupplyItem(properties, UseAnim.EAT, player -> {
            Stamina stamina = Combat.get(player).stamina();
            return stamina.cap() < stamina.nominal() || stamina.current() < stamina.cap();
        }, player -> Combat.changeStamina(player, Stamina::ration), Component.translatable("tooltip.wyverncraft.ration", (int) Stamina.STEP));
    }

    public static SupplyItem potion(Properties properties, int health) {
        return new SupplyItem(properties.craftRemainder(Items.GLASS_BOTTLE), UseAnim.DRINK, Player::isHurt,
                player -> player.heal(health), Component.translatable("tooltip.wyverncraft.potion", health));
    }

    public static SupplyItem meal(Properties properties, int minutes) {
        return new SupplyItem(properties.craftRemainder(Items.BOWL), UseAnim.EAT, player -> true,
                player -> Recovery.eatMeal(player, minutes * TICKS_PER_MINUTE), Component.translatable("tooltip.wyverncraft.meal",
                (int) (Vitals.BASE_HEALTH + Vitals.MEAL_HEALTH), (int) Stamina.MEAL, minutes));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return CombatRules.canUseItems(Combat.get(player)) && useful.test(player) ? ItemUtils.startUsingInstantly(level, player, hand)
                : InteractionResultHolder.pass(player.getItemInHand(hand));
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return USE_TICKS;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return animation;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (user instanceof ServerPlayer player) {
            effect.accept(player);
        }
        if (user.hasInfiniteMaterials()) {
            return stack;
        }
        ItemStack container = getCraftingRemainingItem(stack);
        if (container.isEmpty() || !(user instanceof Player player)) {
            stack.shrink(1);
            return stack;
        }
        return ItemUtils.createFilledResult(stack, player, container);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(description);
    }
}

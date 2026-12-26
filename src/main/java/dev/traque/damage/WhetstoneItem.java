package dev.traque.damage;

import dev.traque.Traque;
import dev.traque.combat.Combat;
import dev.traque.combat.rules.CombatRules;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Held long enough, gives a greatsword its whole edge back. It is not used up. */
@EventBusSubscriber(modid = Traque.ID)
public final class WhetstoneItem extends Item {
    private static final int USE_TICKS = 60;
    // The same strokes as those that are seen.
    private static final int STROKE_TICKS = 10, STONE_HEARD_AT = 5;

    public WhetstoneItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stone = player.getItemInHand(hand);
        if (!CombatRules.canUseItems(Combat.get(player)) || worn(player, hand).isEmpty()) {
            return InteractionResultHolder.pass(stone);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stone);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return USE_TICKS;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        // Drawn by our own client code: the vanilla motions throw the stone off the screen.
        return UseAnim.NONE;
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int ticksLeft) {
        if (ticksLeft % STROKE_TICKS == STONE_HEARD_AT) {
            sound(level, user, SoundEvents.GRINDSTONE_USE, 0.35f, 1.5f);
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (!level.isClientSide && user instanceof Player player) {
            ItemStack weapon = worn(player, user.getUsedItemHand());
            if (!weapon.isEmpty()) {
                weapon.remove(Weapons.EDGE_LOST);
                sound(level, user, SoundEvents.TRIDENT_RETURN, 1, 1.5f);
            }
        }
        return stack;
    }

    /** What the stone in this hand would sharpen: the greatsword in the other hand, or else the most worn one of the hotbar. */
    private static ItemStack worn(Player player, InteractionHand hand) {
        ItemStack other = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (Weapons.isGreatsword(other)) {
            return Weapons.edgeLost(other) > 0 ? other : ItemStack.EMPTY;
        }
        ItemStack worst = ItemStack.EMPTY;
        int most = 0;
        for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (Weapons.isGreatsword(stack) && Weapons.edgeLost(stack) > most) {
                worst = stack;
                most = Weapons.edgeLost(stack);
            }
        }
        return worst;
    }

    private static void sound(Level level, LivingEntity user, SoundEvent sound, float volume, float pitch) {
        if (!level.isClientSide) {
            level.playSound(null, user.getX(), user.getY(), user.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
        }
    }

    @SubscribeEvent
    static void onHurt(LivingDamageEvent.Post event) {
        if (event.getEntity().getUseItem().getItem() instanceof WhetstoneItem
                && event.getNewDamage() + event.getReduction(DamageContainer.Reduction.ABSORPTION) > 0) {
            event.getEntity().stopUsingItem();
        }
    }
}

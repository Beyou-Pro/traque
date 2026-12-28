package dev.wyverncraft.damage;

import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.api.WeaponFamilies;
import dev.wyverncraft.armour.Armour;
import dev.wyverncraft.armour.Skills;
import dev.wyverncraft.armour.rules.Condition;
import dev.wyverncraft.armour.rules.SkillParameter;
import dev.wyverncraft.combat.Combat;
import dev.wyverncraft.combat.rules.CombatRules;
import dev.wyverncraft.equipment.Equipment;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Held long enough, gives the equipped weapon its whole edge back. It is not used up. */
@EventBusSubscriber(modid = Wyverncraft.ID)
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
        if (!CombatRules.canUseItems(Combat.get(player)) || !isWorn(player)) {
            return InteractionResultHolder.pass(stone);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stone);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return user instanceof Player player ? USE_TICKS - (int) Armour.worn(player).value(SkillParameter.SHARPENING_SAVED) : USE_TICKS;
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
        if (user instanceof ServerPlayer player && isWorn(player)) {
            Equipment.weapon(player).remove(Weapons.EDGE_LOST);
            Equipment.of(player).setChanged();
            Skills.begin(player, Condition.POLISHED);
            sound(level, user, SoundEvents.TRIDENT_RETURN, 1, 1.5f);
        }
        return stack;
    }

    /** What there is to sharpen: the equipped weapon and no other, whatever the hands hold. */
    private static boolean isWorn(Player player) {
        ItemStack weapon = Equipment.weapon(player);
        return WeaponFamilies.isWeapon(weapon) && Weapons.edgeLost(weapon) > 0;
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
